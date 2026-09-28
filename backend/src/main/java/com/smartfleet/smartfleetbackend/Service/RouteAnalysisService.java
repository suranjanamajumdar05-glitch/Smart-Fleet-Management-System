package com.smartfleet.smartfleetbackend.Service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Builds per-segment route context from the OSRM polyline and optional OSM/elevation services. */
@Service
public class RouteAnalysisService {
    private static final Logger log = LoggerFactory.getLogger(RouteAnalysisService.class);
    private static final double EARTH_RADIUS_KM = 6371.0;
    private static final int EXTERNAL_LOOKUP_BATCH_SIZE = 20;

    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final double segmentSizeKm;
    private final String overpassUrl;
    private final String elevationUrl;

    public RouteAnalysisService(
            ObjectMapper objectMapper,
            @Value("${route.analysis.segment-size-km:5.0}") double segmentSizeKm,
            @Value("${route.analysis.overpass-url:}") String overpassUrl,
            @Value("${route.analysis.elevation-url:}") String elevationUrl) {
        if (!Double.isFinite(segmentSizeKm) || segmentSizeKm <= 0) {
            throw new IllegalArgumentException("Route segment size must be a positive finite number.");
        }
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(15));
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
        this.segmentSizeKm = segmentSizeKm;
        this.overpassUrl = overpassUrl == null ? "" : overpassUrl.trim();
        this.elevationUrl = elevationUrl == null ? "" : elevationUrl.trim();
    }

    public String analyzeRoute(String encodedPolyline) {
        List<Point> route = decodePolyline(encodedPolyline);
        if (route.size() < 2) {
            throw new IllegalArgumentException("OSRM route geometry must contain at least two coordinates.");
        }
        List<SegmentDraft> segments = segment(route, segmentSizeKm);
        addRoadContext(segments);
        addElevation(segments);
        double geometryDistanceKm = segments.stream()
                .mapToDouble(segment -> segment.endDistanceKm - segment.startDistanceKm)
                .sum();
        List<RouteSegment> result = segments.stream().map(SegmentDraft::toRouteSegment).toList();
        try {
            return objectMapper.writeValueAsString(new RouteAnalysis(segmentSizeKm, geometryDistanceKm, result));
        } catch (Exception exception) {
            throw new IllegalStateException("Could not serialize route analysis.", exception);
        }
    }

    /** Public for deterministic geometry tests; it performs no external requests. */
    public static List<RouteSegment> segmentPolyline(String encodedPolyline, double segmentSizeKm) {
        if (!Double.isFinite(segmentSizeKm) || segmentSizeKm <= 0) {
            throw new IllegalArgumentException("Route segment size must be a positive finite number.");
        }
        List<SegmentDraft> drafts = segment(decodePolyline(encodedPolyline), segmentSizeKm);
        return drafts.stream().map(SegmentDraft::toRouteSegment).toList();
    }

    private void addRoadContext(List<SegmentDraft> segments) {
        if (overpassUrl.isBlank()) return;
        for (int offset = 0; offset < segments.size(); offset += EXTERNAL_LOOKUP_BATCH_SIZE) {
            List<SegmentDraft> batch = segments.subList(offset,
                    Math.min(offset + EXTERNAL_LOOKUP_BATCH_SIZE, segments.size()));
            try {
                StringBuilder query = new StringBuilder("[out:json][timeout:20];(");
                for (SegmentDraft segment : batch) {
                    Point midpoint = pointAt(segment.points, 0.5);
                    query.append("way(around:100,")
                            .append(format(midpoint.latitude)).append(',')
                            .append(format(midpoint.longitude)).append(")[\"highway\"];");
                }
                query.append(");out tags center;");
                String body = "data=" + URLEncoder.encode(query.toString(), StandardCharsets.UTF_8);
                String response = restClient.post().uri(overpassUrl)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .body(body).retrieve().body(String.class);
                List<RoadCandidate> roads = readRoadCandidates(response);
                for (SegmentDraft segment : batch) {
                    Point midpoint = pointAt(segment.points, 0.5);
                    roads.stream()
                            .filter(road -> distanceKm(midpoint, road.center) <= 0.1)
                            .min((left, right) -> Double.compare(
                                    distanceKm(midpoint, left.center), distanceKm(midpoint, right.center)))
                            .ifPresent(road -> segment.setRoadContext(road.tags));
                }
            } catch (Exception exception) {
                log.info("OpenStreetMap route context unavailable for a segment batch ({}).",
                        exception.getClass().getSimpleName());
            }
        }
    }

    private List<RoadCandidate> readRoadCandidates(String response) throws Exception {
        JsonNode root = objectMapper.readTree(response);
        JsonNode elements = root.path("elements");
        List<RoadCandidate> roads = new ArrayList<>();
        if (!elements.isArray()) return roads;
        for (JsonNode element : elements) {
            JsonNode center = element.path("center");
            JsonNode tags = element.path("tags");
            if (!center.path("lat").isNumber() || !center.path("lon").isNumber()) continue;
            Map<String, String> values = Map.of(
                    "highway", tag(tags, "highway"),
                    "surface", tag(tags, "surface"),
                    "smoothness", tag(tags, "smoothness"),
                    "tracktype", tag(tags, "tracktype"));
            roads.add(new RoadCandidate(new Point(center.path("lat").doubleValue(),
                    center.path("lon").doubleValue()), values));
        }
        return roads;
    }

    private String tag(JsonNode tags, String key) {
        JsonNode value = tags.path(key);
        return value.isTextual() ? value.asText() : "";
    }

    private void addElevation(List<SegmentDraft> segments) {
        if (elevationUrl.isBlank()) return;
        List<ElevationTarget> targets = new ArrayList<>();
        for (int segmentIndex = 0; segmentIndex < segments.size(); segmentIndex++) {
            SegmentDraft segment = segments.get(segmentIndex);
            for (int pointIndex = 0; pointIndex < segment.points.size(); pointIndex++) {
                targets.add(new ElevationTarget(segmentIndex, pointIndex, segment.points.get(pointIndex)));
            }
        }
        for (int offset = 0; offset < targets.size(); offset += 100) {
            List<ElevationTarget> batch = targets.subList(offset, Math.min(offset + 100, targets.size()));
            try {
                String locations = formatElevationLocations(batch.stream()
                        .map(target -> new RouteCoordinate(target.point.latitude, target.point.longitude))
                        .toList());
                String request = objectMapper.writeValueAsString(Map.of("locations", locations));
                String response = restClient.post().uri(elevationUrl)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(request).retrieve().body(String.class);
                List<Double> elevations = parseElevationResponse(objectMapper, response);
                if (elevations.size() != batch.size()) continue;
                for (int i = 0; i < batch.size(); i++) {
                    Double elevation = elevations.get(i);
                    if (elevation != null) {
                        ElevationTarget target = batch.get(i);
                        segments.get(target.segmentIndex).setElevation(target.pointIndex, elevation);
                    }
                }
            } catch (Exception exception) {
                log.info("Elevation route context unavailable for a coordinate batch ({}).",
                        exception.getClass().getSimpleName());
            }
        }
    }

    static String formatElevationLocations(List<RouteCoordinate> locations) {
        return locations.stream()
                .map(point -> format(point.latitude) + "," + format(point.longitude))
                .collect(java.util.stream.Collectors.joining("|"));
    }

    static List<Double> parseElevationResponse(ObjectMapper objectMapper, String response) throws Exception {
        JsonNode results = objectMapper.readTree(response).path("results");
        if (!results.isArray()) return List.of();
        List<Double> elevations = new ArrayList<>(results.size());
        for (JsonNode result : results) {
            JsonNode elevation = result.path("elevation");
            elevations.add(elevation.isNumber() && Double.isFinite(elevation.doubleValue())
                    ? elevation.doubleValue() : null);
        }
        return elevations;
    }

    private static List<SegmentDraft> segment(List<Point> route, double segmentSizeKm) {
        if (route.size() < 2) {
            throw new IllegalArgumentException("Route geometry must contain at least two coordinates.");
        }
        List<SegmentDraft> segments = new ArrayList<>();
        double travelledKm = 0.0;
        double segmentStartKm = 0.0;
        SegmentDraft current = new SegmentDraft(1, 0.0);
        current.add(route.get(0));
        for (int edgeIndex = 1; edgeIndex < route.size(); edgeIndex++) {
            Point edgeStart = route.get(edgeIndex - 1);
            Point edgeEnd = route.get(edgeIndex);
            double edgeLengthKm = distanceKm(edgeStart, edgeEnd);
            if (edgeLengthKm == 0) continue;
            double consumedKm = 0.0;
            while (consumedKm < edgeLengthKm) {
                double boundaryKm = segmentStartKm + segmentSizeKm;
                double remainingToBoundary = boundaryKm - travelledKm;
                double chunkKm = Math.min(edgeLengthKm - consumedKm, remainingToBoundary);
                consumedKm += chunkKm;
                travelledKm += chunkKm;
                Point point = interpolate(edgeStart, edgeEnd, consumedKm / edgeLengthKm);
                current.add(point);
                if (travelledKm >= boundaryKm - 1e-10) {
                    current.finish(boundaryKm);
                    segments.add(current);
                    segmentStartKm = boundaryKm;
                    current = new SegmentDraft(segments.size() + 1, segmentStartKm);
                    current.add(point);
                }
            }
        }
        if (travelledKm > segmentStartKm + 1e-10) {
            current.finish(travelledKm);
            segments.add(current);
        }
        return segments;
    }

    private static Point pointAt(List<Point> points, double fraction) {
        double total = 0;
        double[] lengths = new double[points.size() - 1];
        for (int i = 1; i < points.size(); i++) {
            lengths[i - 1] = distanceKm(points.get(i - 1), points.get(i));
            total += lengths[i - 1];
        }
        double target = total * fraction;
        double travelled = 0;
        for (int i = 1; i < points.size(); i++) {
            double edge = lengths[i - 1];
            if (travelled + edge >= target && edge > 0) {
                return interpolate(points.get(i - 1), points.get(i), (target - travelled) / edge);
            }
            travelled += edge;
        }
        return points.get(points.size() - 1);
    }

    private static Point interpolate(Point start, Point end, double fraction) {
        return new Point(start.latitude + (end.latitude - start.latitude) * fraction,
                start.longitude + (end.longitude - start.longitude) * fraction);
    }

    private static double distanceKm(Point left, Point right) {
        double latDelta = Math.toRadians(right.latitude - left.latitude);
        double lonDelta = Math.toRadians(right.longitude - left.longitude);
        double a = Math.sin(latDelta / 2) * Math.sin(latDelta / 2)
                + Math.cos(Math.toRadians(left.latitude)) * Math.cos(Math.toRadians(right.latitude))
                * Math.sin(lonDelta / 2) * Math.sin(lonDelta / 2);
        return EARTH_RADIUS_KM * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.6f", value);
    }

    private static List<Point> decodePolyline(String encoded) {
        if (encoded == null || encoded.isBlank()) {
            throw new IllegalArgumentException("OSRM route geometry is missing.");
        }
        List<Point> points = new ArrayList<>();
        int index = 0;
        int latitude = 0;
        int longitude = 0;
        while (index < encoded.length()) {
            int[] decodedLatitude = decodeComponent(encoded, index);
            latitude += decodedLatitude[0];
            index = decodedLatitude[1];
            int[] decodedLongitude = decodeComponent(encoded, index);
            longitude += decodedLongitude[0];
            index = decodedLongitude[1];
            points.add(new Point(latitude / 1e5, longitude / 1e5));
        }
        return points;
    }

    private static int[] decodeComponent(String encoded, int index) {
        int result = 0;
        int shift = 0;
        int value;
        do {
            if (index >= encoded.length() || shift > 30) {
                throw new IllegalArgumentException("OSRM route geometry is malformed.");
            }
            value = encoded.charAt(index++) - 63;
            if (value < 0 || value > 63) {
                throw new IllegalArgumentException("OSRM route geometry is malformed.");
            }
            result |= (value & 0x1f) << shift;
            shift += 5;
        } while (value >= 0x20);
        int delta = (result & 1) != 0 ? ~(result >> 1) : result >> 1;
        return new int[]{delta, index};
    }

    public record RouteAnalysis(double segmentSizeKm, double geometryDistanceKm, List<RouteSegment> segments) { }
    public record RouteCoordinate(double latitude, double longitude) { }
    public record RouteSegment(int segmentOrder, double startDistanceKm, double endDistanceKm,
                               double distanceKm, List<RouteCoordinate> coordinates,
                               Double minimumElevationMeters, Double maximumElevationMeters,
                               Double elevationGainMeters, Double elevationLossMeters,
                               String highway, String surface, String smoothness, String tracktype) { }

    private record Point(double latitude, double longitude) { }
    private record ElevationTarget(int segmentIndex, int pointIndex, Point point) { }
    private record RoadCandidate(Point center, Map<String, String> tags) { }

    private static final class SegmentDraft {
        private final int order;
        private final double startDistanceKm;
        private double endDistanceKm;
        private final List<Point> points = new ArrayList<>();
        private final List<Double> elevations = new ArrayList<>();
        private String highway;
        private String surface;
        private String smoothness;
        private String tracktype;

        private SegmentDraft(int order, double startDistanceKm) {
            this.order = order;
            this.startDistanceKm = startDistanceKm;
        }

        private void add(Point point) { points.add(point); elevations.add(null); }
        private void finish(double endDistanceKm) { this.endDistanceKm = endDistanceKm; }

        private void setElevation(int pointIndex, double elevation) {
            if (pointIndex >= 0 && pointIndex < elevations.size()) elevations.set(pointIndex, elevation);
        }

        private void setRoadContext(Map<String, String> tags) {
            highway = nonEmpty(tags.get("highway"));
            surface = nonEmpty(tags.get("surface"));
            smoothness = nonEmpty(tags.get("smoothness"));
            tracktype = nonEmpty(tags.get("tracktype"));
        }

        private RouteSegment toRouteSegment() {
            Double min = null;
            Double max = null;
            Double gain = null;
            Double loss = null;
            if (elevations.size() >= 2 && elevations.stream().allMatch(value -> value != null)) {
                min = elevations.stream().mapToDouble(Double::doubleValue).min().orElseThrow();
                max = elevations.stream().mapToDouble(Double::doubleValue).max().orElseThrow();
                double totalGain = 0;
                double totalLoss = 0;
                for (int i = 1; i < elevations.size(); i++) {
                    double delta = elevations.get(i) - elevations.get(i - 1);
                    if (delta > 0) totalGain += delta;
                    else totalLoss -= delta;
                }
                gain = totalGain;
                loss = totalLoss;
            }
            List<RouteCoordinate> coordinates = points.stream()
                    .map(point -> new RouteCoordinate(point.latitude, point.longitude)).toList();
            return new RouteSegment(order, startDistanceKm, endDistanceKm,
                    endDistanceKm - startDistanceKm, coordinates, min, max, gain, loss,
                    highway, surface, smoothness, tracktype);
        }

        private static String nonEmpty(String value) { return value == null || value.isBlank() ? null : value; }
    }
}
