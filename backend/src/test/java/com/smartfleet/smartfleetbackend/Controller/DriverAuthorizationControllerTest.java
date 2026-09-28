package com.smartfleet.smartfleetbackend.Controller;

import com.smartfleet.smartfleetbackend.Config.SecurityConfig;
import com.smartfleet.smartfleetbackend.Repository.DriverVehicleAssignmentRepository;
import com.smartfleet.smartfleetbackend.Repository.TripRepository;
import com.smartfleet.smartfleetbackend.Service.EvidenceService;
import com.smartfleet.smartfleetbackend.Service.TripService;
import com.smartfleet.smartfleetbackend.Service.DriverAccess;
import com.smartfleet.smartfleetbackend.entity.Driver;
import com.smartfleet.smartfleetbackend.entity.DriverVehicleAssignment;
import com.smartfleet.smartfleetbackend.entity.Evidence;
import com.smartfleet.smartfleetbackend.entity.Trip;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@WebMvcTest(controllers = {TripController.class, EvidenceController.class})
@Import({SecurityConfig.class, DriverAccess.class})
class DriverAuthorizationControllerTest {
    @Autowired private MockMvc mvc;

    @MockitoBean private TripService tripService;
    @MockitoBean private EvidenceService evidenceService;
    @MockitoBean private DriverVehicleAssignmentRepository assignmentRepository;
    @MockitoBean private TripRepository tripRepository;
    @MockitoBean private JwtDecoder jwtDecoder;

    @Test
    void authenticatedDriverCanStartTripWithoutAssignmentOwnershipGate() throws Exception {
        when(tripService.startTrip(eq(7L), any(), any(), any(), any(), any(), any()))
                .thenReturn(new Trip());

        mvc.perform(post("/api/trips/start")
                        .with(driverJwt(1L))
                        .param("assignmentId", "7")
                        .param("origin", "Origin")
                        .param("originLatitude", "22.5")
                        .param("originLongitude", "88.3")
                        .param("destination", "Destination")
                        .param("destinationLatitude", "22.6")
                        .param("destinationLongitude", "88.4"))
                .andExpect(status().isOk());

        verify(tripService).startTrip(eq(7L), any(), any(), any(), any(), any(), any());
    }

    @Test
    void authenticatedDriverCanEndOwnTripAndUploadItsEvidence() throws Exception {
        when(tripRepository.findById(42L)).thenReturn(Optional.of(tripOwnedBy(1L)));
        when(tripService.endTrip(eq(42L), any(), any())).thenReturn(new Trip());
        when(evidenceService.uploadEvidence(eq(42L), eq("START_DASHBOARD"), any(), any(), any()))
                .thenReturn(new Evidence());

        mvc.perform(post("/api/trips/42/end")
                        .with(driverJwt(1L))
                        .param("latitude", "22.5")
                        .param("longitude", "88.3"))
                .andExpect(status().isOk());

        mvc.perform(multipart("/api/evidence/upload")
                        .file(new MockMultipartFile("file", "dashboard.jpg", "image/jpeg", new byte[]{1}))
                        .param("tripId", "42")
                        .param("evidenceType", "START_DASHBOARD")
                        .with(driverJwt(1L)))
                .andExpect(status().isOk());
    }

    @Test
    void unauthenticatedOrWrongRoleRequestRemainsBlocked() throws Exception {
        mvc.perform(post("/api/trips/start")
                        .param("assignmentId", "7")
                        .param("origin", "Origin")
                        .param("originLatitude", "22.5")
                        .param("originLongitude", "88.3")
                        .param("destination", "Destination")
                        .param("destinationLatitude", "22.6")
                        .param("destinationLongitude", "88.4"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mvc.perform(post("/api/trips/start")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_MANAGER")))
                        .param("assignmentId", "7")
                        .param("origin", "Origin")
                        .param("originLatitude", "22.5")
                        .param("originLongitude", "88.3")
                        .param("destination", "Destination")
                        .param("destinationLatitude", "22.6")
                        .param("destinationLongitude", "88.4"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void invalidBearerTokenReturnsMachineReadableUnauthorizedResponse() throws Exception {
        when(jwtDecoder.decode("invalid-token")).thenThrow(new BadJwtException("invalid"));

        mvc.perform(post("/api/trips/start")
                        .header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void driverCannotActOnAnotherDriversTripButStartStillRequiresDriverAuthentication() throws Exception {
        when(tripRepository.findById(42L)).thenReturn(Optional.of(tripOwnedBy(2L)));
        when(assignmentRepository.findById(7L)).thenReturn(Optional.of(assignmentOwnedBy(2L)));
        when(tripService.startTrip(eq(7L), any(), any(), any(), any(), any(), any()))
                .thenReturn(new Trip());

        mvc.perform(post("/api/trips/42/end")
                        .with(driverJwt(1L))
                        .param("latitude", "22.5")
                        .param("longitude", "88.3"))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/trips/start")
                        .with(driverJwt(1L))
                        .param("assignmentId", "7")
                        .param("origin", "Origin")
                        .param("originLatitude", "22.5")
                        .param("originLongitude", "88.3")
                        .param("destination", "Destination")
                        .param("destinationLatitude", "22.6")
                        .param("destinationLongitude", "88.4"))
                .andExpect(status().isOk());

        verify(tripService).startTrip(eq(7L), any(), any(), any(), any(), any(), any());
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor driverJwt(long driverId) {
        return jwt().jwt(token -> token.claim("driverId", driverId).claim("roles", List.of("DRIVER")))
                .authorities(new SimpleGrantedAuthority("ROLE_DRIVER"));
    }

    private static DriverVehicleAssignment assignmentOwnedBy(long driverId) {
        Driver driver = new Driver();
        ReflectionTestUtils.setField(driver, "driverId", driverId);
        DriverVehicleAssignment assignment = new DriverVehicleAssignment();
        assignment.setDriver(driver);
        return assignment;
    }

    private static Trip tripOwnedBy(long driverId) {
        Driver driver = new Driver();
        ReflectionTestUtils.setField(driver, "driverId", driverId);
        Trip trip = new Trip();
        trip.setDriver(driver);
        return trip;
    }
}
