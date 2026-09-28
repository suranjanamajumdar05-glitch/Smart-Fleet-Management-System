package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.FuelAnomalyRepository;
import com.smartfleet.smartfleetbackend.Repository.TripRepository;
import com.smartfleet.smartfleetbackend.dto.AdminAlertResponse;
import com.smartfleet.smartfleetbackend.entity.FuelAnomaly;
import com.smartfleet.smartfleetbackend.entity.Trip;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class AdminAlertService {
    private final TripRepository tripRepository;
    private final FuelAnomalyRepository anomalyRepository;
    private final FuelAnomalyService fuelAnomalyService;

    public AdminAlertService(
            TripRepository tripRepository,
            FuelAnomalyRepository anomalyRepository,
            FuelAnomalyService fuelAnomalyService) {
        this.tripRepository = tripRepository;
        this.anomalyRepository = anomalyRepository;
        this.fuelAnomalyService = fuelAnomalyService;
    }

    @Transactional(readOnly = true)
    public List<AdminAlertResponse> getAlerts() {
        List<AdminAlertResponse> alerts = new ArrayList<>();
        Set<Long> anomalousTripIds = new HashSet<>();

        for (FuelAnomaly anomaly : anomalyRepository.findAllByOrderByCreatedAtDesc()) {
            Trip trip = anomaly.getTrip();
            Long tripId = trip.getTripId();
            anomalousTripIds.add(tripId);
            alerts.add(new AdminAlertResponse(
                    "FUEL_ANOMALY:" + anomaly.getFuelAnomalyId(),
                    "FUEL_ANOMALY",
                    "Fuel anomaly detected",
                    "Anomaly detected on Trip #" + tripId + " — "
                            + anomaly.getDeviationPercentage() + "% above expected fuel use.",
                    tripId,
                    anomaly.getCreatedAt(),
                    anomaly.getDriver().getFullName(),
                    anomaly.getVehicle().getVehicleCode(),
                    anomaly.getVehicle().getRegistrationNumber()));
        }

        for (Trip trip : tripRepository.findByStatusIgnoreCase("COMPLETED")) {
            Long tripId = trip.getTripId();
            if (anomalousTripIds.contains(tripId) || !fuelAnomalyService.hasTrustedDashboardReadings(tripId)) {
                continue;
            }
            alerts.add(new AdminAlertResponse(
                    "TRIP_COMPLETED:" + tripId,
                    "TRIP_COMPLETED",
                    "Trip completed without anomaly",
                    "Trip #" + tripId + " completed successfully without a fuel anomaly.",
                    tripId,
                    trip.getEndTime(),
                    trip.getDriver().getFullName(),
                    trip.getVehicle().getVehicleCode(),
                    trip.getVehicle().getRegistrationNumber()));
        }

        alerts.sort((left, right) -> {
            if (left.occurredAt() == null) return right.occurredAt() == null ? 0 : 1;
            if (right.occurredAt() == null) return -1;
            return right.occurredAt().compareTo(left.occurredAt());
        });
        return alerts;
    }
}
