package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.DriverVehicleAssignmentRepository;
import com.smartfleet.smartfleetbackend.Repository.TripRepository;
import com.smartfleet.smartfleetbackend.entity.Driver;
import com.smartfleet.smartfleetbackend.entity.Trip;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DriverAccessTest {
    private final DriverVehicleAssignmentRepository assignments = mock(DriverVehicleAssignmentRepository.class);
    private final TripRepository trips = mock(TripRepository.class);
    private final DriverAccess driverAccess = new DriverAccess(assignments, trips);

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void driverCanAccessOwnTripButNotAnotherDriversTrip() {
        authenticateDriver(10L);
        Driver owner = driver(10L);
        Driver other = driver(11L);
        Trip ownedTrip = new Trip();
        ownedTrip.setDriver(owner);
        Trip otherTrip = new Trip();
        otherTrip.setDriver(other);
        when(trips.findById(1L)).thenReturn(Optional.of(ownedTrip));
        when(trips.findById(2L)).thenReturn(Optional.of(otherTrip));

        assertTrue(driverAccess.canAccessTrip(1L));
        assertFalse(driverAccess.canAccessTrip(2L));
    }

    @Test
    void driverWithoutDriverIdClaimCannotAccessTrip() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(
                "driver", "n/a", new SimpleGrantedAuthority("ROLE_DRIVER")));
        Trip trip = new Trip();
        trip.setDriver(driver(10L));
        when(trips.findById(1L)).thenReturn(Optional.of(trip));

        assertFalse(driverAccess.canAccessTrip(1L));
    }

    private static void authenticateDriver(Long driverId) {
        Instant now = Instant.now();
        Jwt jwt = Jwt.withTokenValue("test-only")
                .header("alg", "HS256")
                .subject("user-" + driverId)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(3600))
                .claim("driverId", driverId)
                .claim("roles", List.of("DRIVER"))
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(
                jwt, List.of(new SimpleGrantedAuthority("ROLE_DRIVER"))));
    }

    private static Driver driver(Long id) {
        Driver driver = new Driver();
        ReflectionTestUtils.setField(driver, "driverId", id);
        return driver;
    }
}
