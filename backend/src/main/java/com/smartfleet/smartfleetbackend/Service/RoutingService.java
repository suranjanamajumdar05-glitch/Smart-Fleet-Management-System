package com.smartfleet.smartfleetbackend.Service;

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

import java.time.Duration;

@Service
public class RoutingService {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String routingUrl;

    @Autowired
    public RoutingService(
            ObjectMapper objectMapper,
            @Value("${osrm.routing-url}") String routingUrl) {
        this(createRestClient(), objectMapper, routingUrl);
    }

    RoutingService(
            RestClient restClient,
            ObjectMapper objectMapper,
            String routingUrl) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.routingUrl = routingUrl.replaceAll("/+$", "");
    }

    private static RestClient createRestClient() {
        SimpleClientHttpRequestFactory requestFactory =
                new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(20));
        return RestClient.builder()
                .requestFactory(requestFactory)
                .build();
    }

    public RouteResult calculateRoute(
            Double originLatitude,
            Double originLongitude,
            Double destinationLatitude,
            Double destinationLongitude) {

        validateCoordinates(originLatitude, originLongitude, "origin");
        validateCoordinates(destinationLatitude, destinationLongitude, "destination");

        String coordinates = originLongitude + "," + originLatitude
                + ";" + destinationLongitude + "," + destinationLatitude;
        String requestUri = routingUrl + "/" + coordinates
                + "?geometries=polyline&overview=full";

        final String response;
        try {
            response = restClient.get()
                    .uri(requestUri)
                    .retrieve()
                    .body(String.class);
        } catch (RestClientException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Road routing service is unavailable");
        }

        try {
            return parseResponse(response);
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Road routing service returned an invalid response");
        }
    }

    private RouteResult parseResponse(String response) throws Exception {
        if (response == null || response.isBlank()) {
            throw new IllegalArgumentException("Empty OSRM response");
        }

        JsonNode root = objectMapper.readTree(response);
        String code = root.path("code").asText("");
        if ("NoRoute".equals(code) || "NoSegment".equals(code)) {
            throw new ResponseStatusException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "No road route could be found for these coordinates");
        }
        if (!"Ok".equals(code)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Road routing service could not calculate a route");
        }

        JsonNode routes = root.path("routes");
        if (!routes.isArray() || routes.isEmpty()) {
            throw new IllegalArgumentException("Missing OSRM routes");
        }

        JsonNode route = routes.get(0);
        JsonNode distance = route.path("distance");
        JsonNode duration = route.path("duration");
        JsonNode geometry = route.path("geometry");
        if (!distance.isNumber()
                || !duration.isNumber()
                || !geometry.isTextual()
                || geometry.asText().isBlank()) {
            throw new IllegalArgumentException("Incomplete OSRM route");
        }

        double distanceMeters = distance.doubleValue();
        double durationSeconds = duration.doubleValue();
        if (!Double.isFinite(distanceMeters)
                || distanceMeters < 0
                || !Double.isFinite(durationSeconds)
                || durationSeconds < 0) {
            throw new IllegalArgumentException("Invalid OSRM route metrics");
        }

        return new RouteResult(distanceMeters, durationSeconds, geometry.asText());
    }

    private void validateCoordinates(Double latitude, Double longitude, String point) {
        if (latitude == null || longitude == null
                || !Double.isFinite(latitude)
                || !Double.isFinite(longitude)
                || latitude < -90 || latitude > 90
                || longitude < -180 || longitude > 180) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid " + point + " coordinates");
        }
    }

    public record RouteResult(
            double distanceMeters,
            double durationSeconds,
            String encodedPolyline) {
    }
}
