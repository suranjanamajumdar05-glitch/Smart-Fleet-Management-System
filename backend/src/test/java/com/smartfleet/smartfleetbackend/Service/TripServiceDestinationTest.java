package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.DriverVehicleAssignmentRepository;
import com.smartfleet.smartfleetbackend.Repository.EvidenceRepository;
import com.smartfleet.smartfleetbackend.Repository.TripRepository;
import com.smartfleet.smartfleetbackend.entity.Trip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TripServiceDestinationTest {

    private static final double EARTH_RADIUS_METERS = 6_371_000.0;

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
        trip.setStatus("ONGOING");
        trip.setDestinationLatitude(0.0);
        trip.setDestinationLongitude(0.0);
        when(tripRepository.findById(42L)).thenReturn(Optional.of(trip));
    }

    @Test
    void destinationWithinThe200MetreRadiusIsReached() {
        double latitudeAt200Metres = Math.toDegrees(200.0 / EARTH_RADIUS_METERS);

        assertTrue(service.isDestinationReached(42L, latitudeAt200Metres, 0.0));
    }

    @Test
    void destinationBeyondThe200MetreRadiusIsNotReached() {
        double latitudeAt201Metres = Math.toDegrees(201.0 / EARTH_RADIUS_METERS);

        assertFalse(service.isDestinationReached(42L, latitudeAt201Metres, 0.0));
    }

    @Test
    void normalTripCannotEndOutsideTheDestinationRadius() {
        double latitudeAt201Metres = Math.toDegrees(201.0 / EARTH_RADIUS_METERS);

        assertThrows(RuntimeException.class,
                () -> service.endTrip(42L, latitudeAt201Metres, 0.0));
        verify(gpsRecordService, never()).updateActualDistance(any());
    }
}
