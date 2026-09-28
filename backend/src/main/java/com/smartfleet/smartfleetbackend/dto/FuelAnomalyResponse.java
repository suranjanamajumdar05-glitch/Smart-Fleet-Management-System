package com.smartfleet.smartfleetbackend.dto;

import com.smartfleet.smartfleetbackend.entity.FuelAnomaly;
import java.time.LocalDateTime;

public record FuelAnomalyResponse(
        Long anomalyId,
        Long tripId,
        String status,
        LocalDateTime createdAt,
        String driverName,
        String driverCode,
        String vehicleCode,
        String registrationNumber,
        Double distanceKm,
        Double fuelConsumedLiters,
        Double expectedFuelLiters,
        Double expectedMileageKmPerLiter,
        Double observedMileageKmPerLiter,
        Double excessFuelLiters,
        Double deviationPercentage) {

    public static FuelAnomalyResponse from(FuelAnomaly anomaly) {
        return new FuelAnomalyResponse(
                anomaly.getFuelAnomalyId(),
                anomaly.getTrip().getTripId(),
                anomaly.getStatus(),
                anomaly.getCreatedAt(),
                anomaly.getDriver().getFullName(),
                anomaly.getDriver().getDriverCode(),
                anomaly.getVehicle().getVehicleCode(),
                anomaly.getVehicle().getRegistrationNumber(),
                anomaly.getDistanceKm(),
                anomaly.getFuelConsumedLiters(),
                anomaly.getExpectedFuelLiters(),
                anomaly.getExpectedMileageKmPerLiter(),
                anomaly.getObservedMileageKmPerLiter(),
                anomaly.getExcessFuelLiters(),
                anomaly.getDeviationPercentage());
    }
}
