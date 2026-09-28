package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.DriverVehicleAssignmentRepository;
import com.smartfleet.smartfleetbackend.Repository.EvidenceRepository;
import com.smartfleet.smartfleetbackend.Repository.TripRepository;
import com.smartfleet.smartfleetbackend.entity.Evidence;
import com.smartfleet.smartfleetbackend.entity.Trip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TripServiceCompletionTest {
    @Mock private TripRepository tripRepository;
    @Mock private EvidenceRepository evidenceRepository;
    @Mock private DriverVehicleAssignmentRepository assignmentRepository;
    @Mock private RoutingService routingService;
    @Mock private RouteAnalysisService routeAnalysisService;
    @Mock private GpsRecordService gpsRecordService;
    @Mock private FuelAnomalyService fuelAnomalyService;

    private TripService service;
    private Trip trip;

    @BeforeEach
    void setUp() {
        service = new TripService(tripRepository, evidenceRepository, assignmentRepository,
                routingService, routeAnalysisService, gpsRecordService, fuelAnomalyService);
        trip = new Trip();
        ReflectionTestUtils.setField(trip, "tripId", 12L);
        trip.setStatus("AWAITING_END_EVIDENCE");
        when(tripRepository.findById(12L)).thenReturn(Optional.of(trip));
    }

    @Test
    void completesOnlyAfterVerifiedStartAndEndAndRunsFuelAnalysis() {
        when(evidenceRepository.findByTrip_TripId(12L)).thenReturn(List.of(
                verifiedEvidence("START_DASHBOARD"), verifiedEvidence("END_DASHBOARD")));
        when(tripRepository.save(trip)).thenReturn(trip);
        when(fuelAnomalyService.evaluateCompletedTrip(trip)).thenReturn(Optional.empty());

        Trip completed = service.completeTrip(12L);

        assertEquals("COMPLETED", completed.getStatus());
        verify(tripRepository).save(trip);
        verify(fuelAnomalyService).evaluateCompletedTrip(trip);
    }

    @Test
    void refusesCompletionWhenEitherStageHasNoVerifiedEvidence() {
        when(evidenceRepository.findByTrip_TripId(12L))
                .thenReturn(List.of(verifiedEvidence("START_DASHBOARD")));

        assertThrows(RuntimeException.class, () -> service.completeTrip(12L));

        verify(tripRepository, never()).save(any());
        verify(fuelAnomalyService, never()).evaluateCompletedTrip(any());
    }

    @Test
    void retryingCompletionForAnAlreadyCompletedTripDoesNotReprocessIt() {
        trip.setStatus("COMPLETED");

        Trip completed = service.completeTrip(12L);

        assertEquals("COMPLETED", completed.getStatus());
        verify(evidenceRepository, never()).findByTrip_TripId(12L);
        verify(fuelAnomalyService, never()).evaluateCompletedTrip(any());
    }

    private Evidence verifiedEvidence(String type) {
        Evidence evidence = new Evidence();
        evidence.setEvidenceType(type);
        evidence.setStatus("VALID");
        return evidence;
    }
}
