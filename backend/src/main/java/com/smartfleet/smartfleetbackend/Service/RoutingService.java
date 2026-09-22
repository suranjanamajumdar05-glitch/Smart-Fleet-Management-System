package com.smartfleet.smartfleetbackend.Service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class RoutingService {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    @Value("${google.maps.routes-api-key}")
    private String apiKey;

    @Value("${google.maps.routes-url}")
    private String routesUrl;

    public RoutingService(ObjectMapper objectMapper) {
        this.restClient = RestClient.create();
        this.objectMapper = objectMapper;
    }

    public RouteResult calculateRoute(
            Double originLatitude,
            Double originLongitude,
            Double destinationLatitude,
            Double destinationLongitude) {

        if (apiKey == null || apiKey.isBlank()) {
            throw new RuntimeException(
                    "Google Maps Routes API key is not configured");
        }

        String requestBody = """
                {
                  "origin": {
                    "location": {
                      "latLng": {
                        "latitude": %s,
                        "longitude": %s
                      }
                    }
                  },
                  "destination": {
                    "location": {
                      "latLng": {
                        "latitude": %s,
                        "longitude": %s
                      }
                    }
                  },
                  "travelMode": "DRIVE",
                  "computeAlternativeRoutes": false,
                  "units": "METRIC"
                }
                """.formatted(
                originLatitude,
                originLongitude,
                destinationLatitude,
                destinationLongitude
        );

        String response = restClient.post()
                .uri(routesUrl)
                .contentType(MediaType.APPLICATION_JSON)
                .header("X-Goog-Api-Key", apiKey)
                .header(
                        "X-Goog-FieldMask",
                        "routes.distanceMeters,"
                                + "routes.duration,"
                                + "routes.polyline.encodedPolyline"
                )
                .body(requestBody)
                .retrieve()
                .body(String.class);

        try {

            JsonNode root = objectMapper.readTree(response);

            JsonNode routes = root.get("routes");

            if (routes == null || !routes.isArray() || routes.isEmpty()) {
                throw new RuntimeException(
                        "No route found");
            }

            JsonNode route = routes.get(0);

            long distanceMeters =
                    route.get("distanceMeters").asLong();

            String durationString =
                    route.get("duration").asText();

            String encodedPolyline =
                    route
                            .get("polyline")
                            .get("encodedPolyline")
                            .asText();

            long durationSeconds =
                    parseDurationSeconds(durationString);

            return new RouteResult(
                    distanceMeters,
                    durationSeconds,
                    encodedPolyline
            );

        } catch (Exception e) {

            throw new RuntimeException(
                    "Failed to process routing response", e);
        }
    }

    private long parseDurationSeconds(String duration) {

        if (duration == null || !duration.endsWith("s")) {
            throw new RuntimeException(
                    "Invalid route duration: " + duration);
        }

        String seconds =
                duration.substring(0, duration.length() - 1);

        return Math.round(Double.parseDouble(seconds));
    }

    public record RouteResult(
            long distanceMeters,
            long durationSeconds,
            String encodedPolyline
    ) {
    }
}