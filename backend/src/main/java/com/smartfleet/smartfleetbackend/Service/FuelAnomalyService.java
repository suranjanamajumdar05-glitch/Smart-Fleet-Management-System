package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.EvidenceRepository;
import com.smartfleet.smartfleetbackend.Repository.FuelAnomalyRepository;
import com.smartfleet.smartfleetbackend.Repository.DashboardReadingRepository;
import com.smartfleet.smartfleetbackend.entity.DashboardReading;
import com.smartfleet.smartfleetbackend.entity.Evidence;
import com.smartfleet.smartfleetbackend.entity.FuelAnomaly;
import com.smartfleet.smartfleetbackend.entity.Trip;
import com.smartfleet.smartfleetbackend.entity.Vehicle;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class FuelAnomalyService {

    private static final Logger log = LoggerFactory.getLogger(FuelAnomalyService.class);
    private static final double DEMO_EXPECTED_MILEAGE_KM_PER_LITER = 7.5;

    private final EvidenceRepository evidenceRepository;
    private final DashboardReadingRepository dashboardReadingRepository;
    private final FuelAnomalyRepository anomalyRepository;

    @Value("${fuel.anomaly.deviation-threshold-percent:20}")
    private double deviationThresholdPercent;

    public FuelAnomalyService(
            EvidenceRepository evidenceRepository,
            DashboardReadingRepository dashboardReadingRepository,
            FuelAnomalyRepository anomalyRepository) {
        this.evidenceRepository = evidenceRepository;
        this.dashboardReadingRepository = dashboardReadingRepository;
        this.anomalyRepository = anomalyRepository;
    }

    /** Reject a bad END reading before it becomes accepted evidence. */
    public void validateEndDashboardReadings(Trip trip, double endOdometerKm, double endFuelPercentage) {
        if (!Double.isFinite(endOdometerKm) || endOdometerKm < 0
                || !Double.isFinite(endFuelPercentage) || endFuelPercentage < 0 || endFuelPercentage > 100) {
            throw invalid("FUEL_ANALYSIS_INVALID", "End dashboard readings are outside their valid ranges.");
        }
        Evidence start = evidenceFor(trip.getTripId(), "START_DASHBOARD");
        DashboardReading startResult = analysisFor(start);
        double startOdometerKm = reading(startResult.getOdometerKm(), "ODOMETER_INVALID");
        double startFuelPercentage = reading(startResult.getFuelLevelPercent(), "FUEL_PERCENTAGE_INVALID");
        if (endOdometerKm <= startOdometerKm) {
            throw invalid("ODOMETER_INVALID", "End odometer must be greater than the start odometer.");
        }
        if (endFuelPercentage >= startFuelPercentage) {
            throw invalid("FUEL_CONSUMPTION_INVALID", "End fuel must be lower than start fuel to calculate trip consumption.");
        }
    }

    @Transactional
    public Optional<FuelAnomaly> evaluateCompletedTrip(Trip trip) {
        if (trip == null || !"COMPLETED".equalsIgnoreCase(trip.getStatus())) {
            return Optional.empty();
        }
        Optional<FuelAnomaly> existing = anomalyRepository.findByTrip_TripId(trip.getTripId());
        if (existing.isPresent()) return existing;

        Evidence start = evidenceFor(trip.getTripId(), "START_DASHBOARD");
        Evidence end = evidenceFor(trip.getTripId(), "END_DASHBOARD");
        DashboardReading startResult = analysisFor(start);
        DashboardReading endResult = analysisFor(end);
        double startOdometer = reading(startResult.getOdometerKm(), "ODOMETER_INVALID");
        double endOdometer = reading(endResult.getOdometerKm(), "ODOMETER_INVALID");
        double startFuelPercent = reading(startResult.getFuelLevelPercent(), "FUEL_PERCENTAGE_INVALID");
        double endFuelPercent = reading(endResult.getFuelLevelPercent(), "FUEL_PERCENTAGE_INVALID");
        if (endOdometer <= startOdometer || endFuelPercent >= startFuelPercent) {
            throw invalid("FUEL_ANALYSIS_INVALID", "Dashboard readings do not show a positive distance and fuel consumption.");
        }

        double distanceKm = endOdometer - startOdometer;
        Vehicle vehicle = trip.getVehicle();
        Double tankCapacity = vehicle.getFuelTankCapacity();
        double expectedMileage = DEMO_EXPECTED_MILEAGE_KM_PER_LITER;
        if (tankCapacity == null || !Double.isFinite(tankCapacity) || tankCapacity <= 0) {
            throw invalid("VEHICLE_CONFIGURATION_INVALID", "Vehicle fuel tank capacity is not configured.");
        }

        double startFuelLiters = tankCapacity * startFuelPercent / 100.0;
        double endFuelLiters = tankCapacity * endFuelPercent / 100.0;
        double fuelUsedLiters = startFuelLiters - endFuelLiters;
        if (!Double.isFinite(distanceKm) || distanceKm <= 0
                || !Double.isFinite(fuelUsedLiters) || fuelUsedLiters <= 0) {
            throw invalid("FUEL_ANALYSIS_INVALID", "Could not calculate finite distance and fuel consumption.");
        }

        double actualMileage = distanceKm / fuelUsedLiters;
        double expectedFuelLiters = distanceKm / expectedMileage;
        if (!Double.isFinite(actualMileage) || !Double.isFinite(expectedFuelLiters) || expectedFuelLiters <= 0) {
            throw invalid("FUEL_ANALYSIS_INVALID", "Fuel analysis produced invalid values.");
        }
        double excessFuelLiters = fuelUsedLiters - expectedFuelLiters;
        double deviationPercent = excessFuelLiters / expectedFuelLiters * 100.0;
        if (!Double.isFinite(deviationPercent)
                || !Double.isFinite(deviationThresholdPercent)
                || deviationThresholdPercent < 0) {
            throw invalid("FUEL_ANALYSIS_INVALID", "Fuel anomaly threshold configuration is invalid.");
        }

        log.info("Fuel analysis tripId={} distanceKm={} actualFuelLiters={} expectedFuelLiters={} deviationPercent={}",
                trip.getTripId(), round(distanceKm), round(fuelUsedLiters), round(expectedFuelLiters), round(deviationPercent));
        if (deviationPercent <= deviationThresholdPercent) return Optional.empty();

        FuelAnomaly anomaly = new FuelAnomaly();
        anomaly.setTrip(trip);
        anomaly.setAssignment(trip.getAssignment());
        anomaly.setDriver(trip.getDriver());
        anomaly.setVehicle(vehicle);
        anomaly.setDistanceKm(round(distanceKm));
        anomaly.setFuelConsumedLiters(round(fuelUsedLiters));
        anomaly.setExpectedFuelLiters(round(expectedFuelLiters));
        anomaly.setExpectedMileageKmPerLiter(expectedMileage);
        anomaly.setObservedMileageKmPerLiter(round(actualMileage));
        anomaly.setExcessFuelLiters(round(excessFuelLiters));
        anomaly.setStatus("OPEN");
        anomaly.setCreatedAt(LocalDateTime.now());
        return Optional.of(anomalyRepository.save(anomaly));
    }

    public List<FuelAnomaly> getAlerts() {
        return anomalyRepository.findAllByOrderByCreatedAtDesc();
    }

    public boolean hasTrustedDashboardReadings(Long tripId) {
        for (String type : List.of("START_DASHBOARD", "END_DASHBOARD")) {
            Evidence evidence = evidenceRepository.findByTrip_TripIdAndEvidenceType(tripId, type).stream()
                    .filter(item -> "VALID".equalsIgnoreCase(item.getStatus()))
                    .findFirst().orElse(null);
            if (evidence == null || !hasTrustedReading(evidence)) {
                return false;
            }
        }
        return true;
    }

    private Evidence evidenceFor(Long tripId, String type) {
        return evidenceRepository.findByTrip_TripIdAndEvidenceType(tripId, type).stream()
                .filter(evidence -> "VALID".equalsIgnoreCase(evidence.getStatus()))
                .findFirst()
                .orElseThrow(() -> invalid("DASHBOARD_DATA_NOT_FOUND", type + " evidence has not been verified."));
    }

    private DashboardReading analysisFor(Evidence evidence) {
        DashboardReading reading = dashboardReadingRepository
                .findFirstByEvidence_EvidenceIdOrderByRecordedAtDesc(evidence.getEvidenceId())
                .filter(this::isTrustedAnalysis)
                .orElseThrow(() -> invalid("DASHBOARD_DATA_NOT_FOUND", "Dashboard readings are missing."));
        if (!sameReading(evidence.getOdometerKm(), reading.getOdometerKm())
                || !sameReading(evidence.getFuelLevelPercent(), reading.getFuelLevelPercent())) {
            throw invalid("DASHBOARD_DATA_MISMATCH", "Evidence and dashboard reading values do not match.");
        }
        return reading;
    }

    private boolean hasTrustedReading(Evidence evidence) {
        return dashboardReadingRepository
                .findFirstByEvidence_EvidenceIdOrderByRecordedAtDesc(evidence.getEvidenceId())
                .filter(this::isTrustedAnalysis)
                .filter(value -> sameReading(evidence.getOdometerKm(), value.getOdometerKm()))
                .filter(value -> sameReading(evidence.getFuelLevelPercent(), value.getFuelLevelPercent()))
                .isPresent();
    }

    private boolean isTrustedAnalysis(DashboardReading reading) {
        return "HARDCODED_DEMO".equalsIgnoreCase(reading.getReadingSource());
    }

    private boolean sameReading(Double left, Double right) {
        return left != null && right != null && Double.compare(left, right) == 0;
    }

    private double reading(Double value, String code) {
        if (value == null) throw invalid(code, "A required dashboard value is missing.");
        if (!Double.isFinite(value) || value < 0
                || ("FUEL_PERCENTAGE_INVALID".equals(code) && value > 100)) {
            throw invalid(code, "A dashboard reading is not a valid finite number.");
        }
        return value;
    }

    private ResponseStatusException invalid(String code, String message) {
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, code + ": " + message);
    }

    private double round(double value) { return Math.round(value * 100.0) / 100.0; }
}
