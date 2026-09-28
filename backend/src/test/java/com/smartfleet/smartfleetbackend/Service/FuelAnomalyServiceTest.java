package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.EvidenceRepository;
import com.smartfleet.smartfleetbackend.Repository.FuelAnomalyRepository;
import com.smartfleet.smartfleetbackend.Repository.DashboardReadingRepository;
import com.smartfleet.smartfleetbackend.entity.DashboardReading;
import com.smartfleet.smartfleetbackend.entity.Evidence;
import com.smartfleet.smartfleetbackend.entity.FuelAnomaly;
import com.smartfleet.smartfleetbackend.entity.Trip;
import com.smartfleet.smartfleetbackend.entity.Vehicle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FuelAnomalyServiceTest {

    @Mock private EvidenceRepository evidenceRepository;
    @Mock private DashboardReadingRepository dashboardReadingRepository;
    @Mock private FuelAnomalyRepository anomalyRepository;

    private FuelAnomalyService service;
    private Trip trip;

    @BeforeEach
    void setUp() {
        service = new FuelAnomalyService(evidenceRepository, dashboardReadingRepository, anomalyRepository);
        ReflectionTestUtils.setField(service, "deviationThresholdPercent", 20.0);

        Vehicle vehicle = new Vehicle();
        vehicle.setFuelTankCapacity(100.0);
        vehicle.setOwnerExpectedMileage(20.0);
        trip = new Trip();
        trip.setStatus("COMPLETED");
        trip.setVehicle(vehicle);
        ReflectionTestUtils.setField(trip, "tripId", 7L);
    }

    @Test
    void calculatesExcessFuelAndPersistsAnomalyOverConfiguredThreshold() {
        Evidence startEvidence = verifiedEvidence(1L);
        Evidence endEvidence = verifiedEvidence(2L);
        when(anomalyRepository.findByTrip_TripId(any())).thenReturn(Optional.empty());
        when(evidenceRepository.findByTrip_TripIdAndEvidenceType(any(), eq("START_DASHBOARD")))
                .thenReturn(List.of(startEvidence));
        when(evidenceRepository.findByTrip_TripIdAndEvidenceType(any(), eq("END_DASHBOARD")))
                .thenReturn(List.of(endEvidence));
        when(dashboardReadingRepository.findFirstByEvidence_EvidenceIdOrderByRecordedAtDesc(1L))
                .thenReturn(Optional.of(readings(startEvidence, 205343, 80)));
        when(dashboardReadingRepository.findFirstByEvidence_EvidenceIdOrderByRecordedAtDesc(2L))
                .thenReturn(Optional.of(readings(endEvidence, 205543, 40)));
        when(anomalyRepository.save(any(FuelAnomaly.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Optional<FuelAnomaly> result = service.evaluateCompletedTrip(trip);

        assertTrue(result.isPresent());
        assertEquals(200.0, result.get().getDistanceKm());
        assertEquals(40.0, result.get().getFuelConsumedLiters());
        assertEquals(200.0 / 7.5, result.get().getExpectedFuelLiters(), 0.01);
        assertEquals(((40.0 - (200.0 / 7.5)) / (200.0 / 7.5)) * 100,
                result.get().getDeviationPercentage(), 0.01);
        verify(anomalyRepository).save(any(FuelAnomaly.class));
    }

    @Test
    void suppliedDemoReadingsCreateAnomalyForAdmin() {
        stubCompletedTripReadings("205343", "35", "205361", "10");
        when(anomalyRepository.save(any(FuelAnomaly.class))).thenAnswer(invocation -> invocation.getArgument(0));

        FuelAnomaly anomaly = service.evaluateCompletedTrip(trip).orElseThrow();

        assertEquals(18.0, anomaly.getDistanceKm());
        assertEquals(25.0, anomaly.getFuelConsumedLiters());
        assertEquals(2.4, anomaly.getExpectedFuelLiters(), 0.01);
        assertEquals(7.5, anomaly.getExpectedMileageKmPerLiter());
    }

    @Test
    void doesNotCreateAnomalyAtOrBelowThreshold() {
        Evidence startEvidence = verifiedEvidence(1L);
        Evidence endEvidence = verifiedEvidence(2L);
        when(anomalyRepository.findByTrip_TripId(any())).thenReturn(Optional.empty());
        when(evidenceRepository.findByTrip_TripIdAndEvidenceType(any(), eq("START_DASHBOARD")))
                .thenReturn(List.of(startEvidence));
        when(evidenceRepository.findByTrip_TripIdAndEvidenceType(any(), eq("END_DASHBOARD")))
                .thenReturn(List.of(endEvidence));
        when(dashboardReadingRepository.findFirstByEvidence_EvidenceIdOrderByRecordedAtDesc(1L))
                .thenReturn(Optional.of(readings(startEvidence, 1000, 80)));
        when(dashboardReadingRepository.findFirstByEvidence_EvidenceIdOrderByRecordedAtDesc(2L))
                .thenReturn(Optional.of(readings(endEvidence, 1200, 70)));

        Optional<FuelAnomaly> result = service.evaluateCompletedTrip(trip);

        assertTrue(result.isEmpty());
    }

    @Test
    void rejectsFuelPercentagesOutsideDashboardRange() {
        stubCompletedTripReadings("1000", "80", "1200", "101");

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.evaluateCompletedTrip(trip));

        assertEquals(422, error.getStatusCode().value());
        assertTrue(error.getReason().contains("FUEL_PERCENTAGE_INVALID"));
    }

    @Test
    void rejectsNegativeDistanceAndZeroFuelConsumption() {
        stubCompletedTripReadings("1200", "80", "1000", "70");
        ResponseStatusException negativeDistance = assertThrows(ResponseStatusException.class,
                () -> service.evaluateCompletedTrip(trip));
        assertTrue(negativeDistance.getReason().contains("FUEL_ANALYSIS_INVALID"));

        stubCompletedTripReadings("1000", "80", "1100", "80");
        ResponseStatusException zeroFuel = assertThrows(ResponseStatusException.class,
                () -> service.evaluateCompletedTrip(trip));
        assertTrue(zeroFuel.getReason().contains("FUEL_ANALYSIS_INVALID"));
    }

    @Test
    void rejectsMissingOrInvalidVehicleFuelConfiguration() {
        stubCompletedTripReadings("1000", "80", "1100", "70");
        trip.getVehicle().setFuelTankCapacity(null);

        ResponseStatusException missingTankCapacity = assertThrows(ResponseStatusException.class,
                () -> service.evaluateCompletedTrip(trip));

        assertTrue(missingTankCapacity.getReason().contains("VEHICLE_CONFIGURATION_INVALID"));

        trip.getVehicle().setFuelTankCapacity(100.0);
    }

    @Test
    void rejectsNonFiniteOdometerReadings() {
        stubCompletedTripReadings("1000", "80", "Infinity", "70");

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.evaluateCompletedTrip(trip));

        assertTrue(error.getReason().contains("ODOMETER_INVALID"));
    }

    private void stubCompletedTripReadings(String startOdometer, String startFuel,
                                           String endOdometer, String endFuel) {
        Evidence startEvidence = verifiedEvidence(1L);
        Evidence endEvidence = verifiedEvidence(2L);
        when(anomalyRepository.findByTrip_TripId(any())).thenReturn(Optional.empty());
        when(evidenceRepository.findByTrip_TripIdAndEvidenceType(any(), eq("START_DASHBOARD")))
                .thenReturn(List.of(startEvidence));
        when(evidenceRepository.findByTrip_TripIdAndEvidenceType(any(), eq("END_DASHBOARD")))
                .thenReturn(List.of(endEvidence));
        double startOdometerValue = Double.parseDouble(startOdometer);
        double startFuelValue = Double.parseDouble(startFuel);
        double endOdometerValue = Double.parseDouble(endOdometer);
        double endFuelValue = Double.parseDouble(endFuel);
        when(dashboardReadingRepository.findFirstByEvidence_EvidenceIdOrderByRecordedAtDesc(1L))
                .thenReturn(Optional.of(readings(startEvidence, startOdometerValue, startFuelValue)));
        when(dashboardReadingRepository.findFirstByEvidence_EvidenceIdOrderByRecordedAtDesc(2L))
                .thenReturn(Optional.of(readings(endEvidence, endOdometerValue, endFuelValue)));
    }

    private Evidence verifiedEvidence(long id) {
        Evidence evidence = mock(Evidence.class);
        when(evidence.getEvidenceId()).thenReturn(id);
        when(evidence.getStatus()).thenReturn("VALID");
        when(evidence.getOdometerKm()).thenReturn(null);
        when(evidence.getFuelLevelPercent()).thenReturn(null);
        return evidence;
    }

    private DashboardReading readings(Evidence evidence, double odometer, double fuel) {
        when(evidence.getOdometerKm()).thenReturn(odometer);
        when(evidence.getFuelLevelPercent()).thenReturn(fuel);
        DashboardReading result = new DashboardReading();
        result.setEvidence(evidence);
        result.setOdometerKm(odometer);
        result.setFuelLevelPercent(fuel);
        result.setReadingSource("HARDCODED_DEMO");
        return result;
    }
}
