package com.smartfleet.smartfleetbackend.Service;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RouteAnalysisServiceTest {

    @Test
    void segmentsRouteByCumulativeGeometryDistanceAcrossVertices() {
        String route = encodePolyline(List.of(
                new Coordinate(0.0, 0.0),
                new Coordinate(0.0, 0.03),
                new Coordinate(0.0, 0.06),
                new Coordinate(0.0, 0.09)));

        List<RouteAnalysisService.RouteSegment> segments =
                RouteAnalysisService.segmentPolyline(route, 5.0);

        assertEquals(3, segments.size());
        assertEquals(1, segments.get(0).segmentOrder());
        assertEquals(2, segments.get(1).segmentOrder());
        assertEquals(3, segments.get(2).segmentOrder());
        assertEquals(0.0, segments.get(0).startDistanceKm(), 1e-6);
        assertEquals(5.0, segments.get(0).endDistanceKm(), 1e-6);
        assertEquals(5.0, segments.get(1).startDistanceKm(), 1e-6);
        assertEquals(10.0, segments.get(1).endDistanceKm(), 1e-6);
        assertEquals(10.0, segments.get(2).startDistanceKm(), 1e-6);
        assertEquals(10.0075, segments.get(2).endDistanceKm(), 0.01);
        assertEquals(5.0, segments.get(0).distanceKm(), 1e-6);
        assertEquals(5.0, segments.get(1).distanceKm(), 1e-6);
        assertEquals(0.0075, segments.get(2).distanceKm(), 0.01);
        assertEquals(0.0, segments.get(0).coordinates().get(0).longitude(), 1e-6);
        assertEquals(0.09, segments.get(2).coordinates()
                .get(segments.get(2).coordinates().size() - 1).longitude(), 1e-5);
    }

    @Test
    void rejectsInvalidSegmentSizeAndMalformedGeometry() {
        assertThrows(IllegalArgumentException.class,
                () -> RouteAnalysisService.segmentPolyline("???", 0.0));
        assertThrows(IllegalArgumentException.class,
                () -> RouteAnalysisService.segmentPolyline("", 5.0));
    }

    @Test
    void formatsOpenTopoLocationsAndParsesItsElevationResponse() throws Exception {
        ObjectMapper objectMapper = new ObjectMapper();
        String locations = RouteAnalysisService.formatElevationLocations(List.of(
                new RouteAnalysisService.RouteCoordinate(12.5, 160.2),
                new RouteAnalysisService.RouteCoordinate(-10.6, 130.0)));
        String response = """
                {"results":[
                  {"elevation":45,"location":{"lat":12.5,"lng":160.2},"dataset":"srtm30m"},
                  {"elevation":402,"location":{"lat":-10.6,"lng":130.0},"dataset":"srtm30m"}
                ],"status":"OK"}
                """;

        List<Double> elevations = RouteAnalysisService.parseElevationResponse(objectMapper, response);

        assertEquals("12.500000,160.200000|-10.600000,130.000000", locations);
        assertEquals(List.of(45.0, 402.0), elevations);
    }

    private static String encodePolyline(List<Coordinate> coordinates) {
        StringBuilder encoded = new StringBuilder();
        int previousLatitude = 0;
        int previousLongitude = 0;
        for (Coordinate coordinate : coordinates) {
            int latitude = (int) Math.round(coordinate.latitude * 1e5);
            int longitude = (int) Math.round(coordinate.longitude * 1e5);
            encodeValue(latitude - previousLatitude, encoded);
            encodeValue(longitude - previousLongitude, encoded);
            previousLatitude = latitude;
            previousLongitude = longitude;
        }
        return encoded.toString();
    }

    private static void encodeValue(int value, StringBuilder output) {
        int encoded = value < 0 ? ~(value << 1) : value << 1;
        while (encoded >= 0x20) {
            output.append((char) ((0x20 | (encoded & 0x1f)) + 63));
            encoded >>= 5;
        }
        output.append((char) (encoded + 63));
    }

    private record Coordinate(double latitude, double longitude) { }
}
