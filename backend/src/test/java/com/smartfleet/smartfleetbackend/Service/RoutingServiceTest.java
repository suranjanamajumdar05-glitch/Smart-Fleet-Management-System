package com.smartfleet.smartfleetbackend.Service;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class RoutingServiceTest {

    private static final String ROUTING_URL =
            "https://router.project-osrm.org/route/v1/driving";
    private static final String ROUTE_URI = ROUTING_URL
            + "/88.3,22.5;88.4,22.6?geometries=polyline&overview=full";
    private static final String OK_RESPONSE = """
            {
              "code": "Ok",
              "routes": [{
                "distance": 18234.5,
                "duration": 845.6,
                "geometry": "_p~iF~ps|U_ulLnnqC_mqNvxq`@"
              }]
            }
            """;

    private MockRestServiceServer server;
    private RoutingService routingService;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        ObjectMapper objectMapper = JsonMapper.builder().build();
        routingService = new RoutingService(builder.build(), objectMapper, ROUTING_URL);
    }

    @Test
    void requestsFullPrecisionFiveRoadGeometryWithLongitudeFirst() {
        server.expect(requestTo(ROUTE_URI))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(OK_RESPONSE, MediaType.APPLICATION_JSON));

        RoutingService.RouteResult route = routingService.calculateRoute(
                22.5, 88.3, 22.6, 88.4);

        assertEquals(18234.5, route.distanceMeters());
        assertEquals(845.6, route.durationSeconds());
        assertEquals("_p~iF~ps|U_ulLnnqC_mqNvxq`@", route.encodedPolyline());
        server.verify();
    }

    @Test
    void reportsNoRouteAsUnprocessableEntity() {
        server.expect(requestTo(ROUTE_URI))
                .andRespond(withSuccess(
                        "{\"code\":\"NoRoute\",\"routes\":[]}",
                        MediaType.APPLICATION_JSON));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> routingService.calculateRoute(22.5, 88.3, 22.6, 88.4));

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, error.getStatusCode());
        server.verify();
    }

    @Test
    void reportsMalformedOsrmResponseAsBadGateway() {
        server.expect(requestTo(ROUTE_URI))
                .andRespond(withSuccess("{\"code\":\"Ok\"}", MediaType.APPLICATION_JSON));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> routingService.calculateRoute(22.5, 88.3, 22.6, 88.4));

        assertEquals(HttpStatus.BAD_GATEWAY, error.getStatusCode());
        server.verify();
    }

    @Test
    void mapsHttpAndTimeoutFailuresToSafeBadGatewayErrors() {
        server.expect(requestTo(ROUTE_URI))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        server.expect(requestTo(ROUTE_URI))
                .andRespond(withException(new IOException("timed out")));

        ResponseStatusException httpError = assertThrows(
                ResponseStatusException.class,
                () -> routingService.calculateRoute(22.5, 88.3, 22.6, 88.4));
        assertEquals(HttpStatus.BAD_GATEWAY, httpError.getStatusCode());

        ResponseStatusException timeoutError = assertThrows(
                ResponseStatusException.class,
                () -> routingService.calculateRoute(22.5, 88.3, 22.6, 88.4));
        assertEquals(HttpStatus.BAD_GATEWAY, timeoutError.getStatusCode());
        server.verify();
    }

    @Test
    void rejectsInvalidCoordinatesBeforeCallingOsrm() {
        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> routingService.calculateRoute(Double.NaN, 88.3, 22.6, 88.4));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        server.verify();
    }
}
