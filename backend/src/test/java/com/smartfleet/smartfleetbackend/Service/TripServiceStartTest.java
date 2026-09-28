package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.DriverVehicleAssignmentRepository;
import com.smartfleet.smartfleetbackend.Repository.EvidenceRepository;
import com.smartfleet.smartfleetbackend.Repository.TripRepository;
import com.smartfleet.smartfleetbackend.entity.Driver;
import com.smartfleet.smartfleetbackend.entity.DriverVehicleAssignment;
import com.smartfleet.smartfleetbackend.entity.Trip;
import com.smartfleet.smartfleetbackend.entity.Vehicle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TripServiceStartTest {
    @Mock private TripRepository trips;
    @Mock private EvidenceRepository evidence;
    @Mock private DriverVehicleAssignmentRepository assignments;
    @Mock private RoutingService routing;
    @Mock private RouteAnalysisService routeAnalysis;
    @Mock private GpsRecordService gps;
    @Mock private FuelAnomalyService fuel;

    private TripService service;
    private DriverVehicleAssignment assignment;

    @BeforeEach
    void setUp() {
        service = new TripService(trips, evidence, assignments, routing, routeAnalysis, gps, fuel);
        Driver driver = new Driver();
        ReflectionTestUtils.setField(driver, "driverId", 9L);
        Vehicle vehicle = new Vehicle();
        ReflectionTestUtils.setField(vehicle, "vehicleId", 6L);
        assignment = new DriverVehicleAssignment();
        ReflectionTestUtils.setField(assignment, "assignmentId", 14L);
        assignment.setDriver(driver);
        assignment.setVehicle(vehicle);
        assignment.setAssignedDate(LocalDate.now());
        assignment.setStatus("ACTIVE");
        when(assignments.findByIdForUpdate(14L)).thenReturn(Optional.of(assignment));
    }

    @Test
    void retryWithSameRouteReturnsTheExistingPendingTripId() {
        Trip existing = trip("AWAITING_START_EVIDENCE");
        when(trips.findByAssignment_AssignmentIdAndStatusIn(14L,
                List.of("ONGOING", "AWAITING_START_EVIDENCE"))).thenReturn(List.of(existing));

        Trip recovered = service.startTrip(14L, "Origin", 22.5, 88.3,
                "Destination", 22.6, 88.4);

        assertSame(existing, recovered);
        assertEquals(73L, recovered.getTripId());
        verify(routing, never()).calculateRoute(any(), any(), any(), any());
        verify(trips, never()).save(any());
    }

    @Test
    void retryWithDifferentRouteDoesNotCreateAnotherTrip() {
        Trip existing = trip("AWAITING_START_EVIDENCE");
        when(trips.findByAssignment_AssignmentIdAndStatusIn(14L,
                List.of("ONGOING", "AWAITING_START_EVIDENCE"))).thenReturn(List.of(existing));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.startTrip(14L, "Origin", 22.5, 88.3,
                        "Different destination", 22.7, 88.5));

        assertEquals(409, error.getStatusCode().value());
        verify(trips, never()).save(any());
    }

    @Test
    void newTripReturnsTheDatabaseAssignedIdInPendingEvidenceState() {
        when(trips.findByAssignment_AssignmentIdAndStatusIn(14L,
                List.of("ONGOING", "AWAITING_START_EVIDENCE"))).thenReturn(List.of());
        when(routing.calculateRoute(22.5, 88.3, 22.6, 88.4))
                .thenReturn(new RoutingService.RouteResult(12000, 600, "encoded-route"));
        when(routeAnalysis.analyzeRoute("encoded-route")).thenReturn("{}");
        when(trips.save(any())).thenAnswer(invocation -> {
            Trip saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "tripId", 91L);
            return saved;
        });

        Trip created = service.startTrip(14L, "Origin", 22.5, 88.3,
                "Destination", 22.6, 88.4);

        assertEquals(91L, created.getTripId());
        assertEquals("AWAITING_START_EVIDENCE", created.getStatus());
        verify(trips, times(1)).save(any());
    }

    private Trip trip(String status) {
        Trip trip = new Trip();
        ReflectionTestUtils.setField(trip, "tripId", 73L);
        trip.setAssignment(assignment);
        trip.setDriver(assignment.getDriver());
        trip.setVehicle(assignment.getVehicle());
        trip.setStatus(status);
        trip.setOrigin("Origin");
        trip.setOriginLatitude(22.5);
        trip.setOriginLongitude(88.3);
        trip.setDestination("Destination");
        trip.setDestinationLatitude(22.6);
        trip.setDestinationLongitude(88.4);
        return trip;
    }
}
