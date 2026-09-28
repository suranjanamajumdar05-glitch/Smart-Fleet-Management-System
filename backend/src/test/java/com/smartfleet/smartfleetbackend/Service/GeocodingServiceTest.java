package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.dto.GeocodingResult;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GeocodingServiceTest {

    private MockRestServiceServer server;
    private GeocodingService service;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        ObjectMapper mapper = JsonMapper.builder().build();
        service = new GeocodingService(builder.build(), mapper, "https://nominatim.test/search");
    }

    @Test
    void searchesUserSuppliedSpecificAddressAndReturnsSelectableCoordinates() {
        String uri = "https://nominatim.test/search?q=Warehouse%20Kolkata%20700001"
                + "&format=jsonv2&addressdetails=1&limit=5&accept-language=en";
        server.expect(requestTo(uri))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("User-Agent", "SmartFleetDriver/1.0 (fleet management application)"))
                .andRespond(withSuccess("""
                        [{
                          "name":"Central Warehouse",
                          "display_name":"Central Warehouse, B.B.D. Bagh, Kolkata, West Bengal, 700001, India",
                          "lat":"22.5726",
                          "lon":"88.3639",
                          "address":{"suburb":"B.B.D. Bagh","city":"Kolkata","postcode":"700001"}
                        }]
                        """, MediaType.APPLICATION_JSON));

        List<GeocodingResult> results = service.search("Warehouse Kolkata 700001");

        assertEquals(1, results.size());
        assertEquals("Central Warehouse", results.getFirst().name());
        assertEquals("B.B.D. Bagh", results.getFirst().locality());
        assertEquals("700001", results.getFirst().postcode());
        assertEquals(22.5726, results.getFirst().latitude());
        assertEquals(88.3639, results.getFirst().longitude());
        server.verify();
    }

    @Test
    void acceptsCityLocalityPoiAndPostcodeAddressQueriesWithoutCityOnlyRestrictions() {
        List<String> queries = List.of(
                "Kolkata",
                "Durgapur",
                "South City Mall, Kolkata",
                "S Planet Kolkata",
                "warehouse south kolkata 700001",
                "godown Durgapur 713201");
        List<String> encodedQueries = List.of(
                "Kolkata",
                "Durgapur",
                "South%20City%20Mall,%20Kolkata",
                "S%20Planet%20Kolkata",
                "warehouse%20south%20kolkata%20700001",
                "godown%20Durgapur%20713201");

        for (int index = 0; index < queries.size(); index++) {
            server.expect(requestTo("https://nominatim.test/search?q=" + encodedQueries.get(index)
                            + "&format=jsonv2&addressdetails=1&limit=5&accept-language=en"))
                    .andExpect(method(HttpMethod.GET))
                    .andRespond(withSuccess("""
                            [{"name":"Match %d","display_name":"Match %d, Example","lat":"22.5","lon":"88.4","address":{"city":"Kolkata","postcode":"700001"}}]
                            """.formatted(index, index), MediaType.APPLICATION_JSON));
        }

        for (String query : queries) {
            List<GeocodingResult> results = service.search(query);
            assertEquals(1, results.size(), query);
            assertEquals(22.5, results.getFirst().latitude(), query);
            assertEquals(88.4, results.getFirst().longitude(), query);
        }
        server.verify();
    }

    @Test
    void rejectsBlankAndOverlongSearchQueriesBeforeRequestingProvider() {
        assertThrows(ResponseStatusException.class, () -> service.search("  "));
        assertThrows(ResponseStatusException.class, () -> service.search("x"));
        assertThrows(ResponseStatusException.class, () -> service.search("a".repeat(201)));
        server.verify();
    }
}


