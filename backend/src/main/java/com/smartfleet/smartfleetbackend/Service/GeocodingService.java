package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.dto.GeocodingResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class GeocodingService {

    private static final long MIN_REQUEST_INTERVAL_MILLIS = 1_000;
    private static final int MAX_CACHED_QUERIES = 256;

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String searchUrl;
    private final Map<String, List<GeocodingResult>> cache =
            new LinkedHashMap<>(128, 0.75f, true);
    private long lastRequestStartedAt;

    @Autowired
    public GeocodingService(
            ObjectMapper objectMapper,
            @Value("${nominatim.search-url:https://nominatim.openstreetmap.org/search}") String searchUrl) {
        this(createRestClient(), objectMapper, searchUrl);
    }

    GeocodingService(RestClient restClient, ObjectMapper objectMapper, String searchUrl) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.searchUrl = searchUrl;
    }

    public List<GeocodingResult> search(String query) {
        if (query == null || query.isBlank() || query.trim().length() < 2
                || query.trim().length() > 200) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Enter a location between 2 and 200 characters");
        }

        String normalizedQuery = query.trim().replaceAll("\\s+", " ");
        String cacheKey = normalizedQuery.toLowerCase(Locale.ROOT);
        synchronized (cache) {
            List<GeocodingResult> cached = cache.get(cacheKey);
            if (cached != null) {
                return cached;
            }
        }

        waitForRateLimit();
        var uri = UriComponentsBuilder.fromUriString(searchUrl)
                .queryParam("q", normalizedQuery)
                .queryParam("format", "jsonv2")
                .queryParam("addressdetails", 1)
                .queryParam("limit", 5)
                .queryParam("accept-language", "en")
                .build()
                .encode()
                .toUri();

        try {
            String body = restClient.get()
                    .uri(uri)
                    .header("User-Agent", "SmartFleetDriver/1.0 (fleet management application)")
                    .header("Accept", "application/json")
                    .retrieve()
                    .body(String.class);
            List<GeocodingResult> results = parseResults(body);
            synchronized (cache) {
                cache.put(cacheKey, results);
                if (cache.size() > MAX_CACHED_QUERIES) {
                    cache.remove(cache.keySet().iterator().next());
                }
            }
            return results;
        } catch (RestClientException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "The location search service is temporarily unavailable");
        } catch (Exception exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "The location search service returned an invalid response");
        }
    }

    private synchronized void waitForRateLimit() {
        long now = System.currentTimeMillis();
        long waitMillis = MIN_REQUEST_INTERVAL_MILLIS - (now - lastRequestStartedAt);
        if (lastRequestStartedAt != 0 && waitMillis > 0) {
            try {
                Thread.sleep(waitMillis);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "Location search was interrupted");
            }
        }
        lastRequestStartedAt = System.currentTimeMillis();
    }

    List<GeocodingResult> parseResults(String body) throws Exception {
        JsonNode root = objectMapper.readTree(body);
        if (!root.isArray()) {
            throw new IllegalArgumentException("Nominatim response must be a list");
        }
        List<GeocodingResult> results = new ArrayList<>();
        for (JsonNode result : root) {
            double latitude = Double.parseDouble(result.path("lat").asText());
            double longitude = Double.parseDouble(result.path("lon").asText());
            if (!Double.isFinite(latitude) || !Double.isFinite(longitude)
                    || latitude < -90 || latitude > 90
                    || longitude < -180 || longitude > 180) {
                continue;
            }
            JsonNode address = result.path("address");
            String displayName = result.path("display_name").asText("");
            String name = result.path("name").asText("");
            if (name.isBlank()) {
                name = displayName.contains(",")
                        ? displayName.substring(0, displayName.indexOf(',')).trim()
                        : displayName;
            }
            String locality = firstNonBlank(
                    address.path("neighbourhood").asText(""),
                    address.path("suburb").asText(""),
                    address.path("city_district").asText(""),
                    address.path("city").asText(""),
                    address.path("town").asText(""),
                    address.path("village").asText(""),
                    address.path("municipality").asText(""),
                    address.path("county").asText(""),
                    address.path("state").asText(""));
            results.add(new GeocodingResult(
                    name,
                    displayName,
                    locality,
                    address.path("postcode").asText(""),
                    latitude,
                    longitude));
        }
        return List.copyOf(results);
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) return value;
        }
        return "";
    }

    private static RestClient createRestClient() {
        SimpleClientHttpRequestFactory requestFactory =
                new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(10));
        return RestClient.builder().requestFactory(requestFactory).build();
    }
}
