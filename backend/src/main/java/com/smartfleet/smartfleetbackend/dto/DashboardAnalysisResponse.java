package com.smartfleet.smartfleetbackend.dto;

public record DashboardAnalysisResponse(
        boolean success,
        Double odometerKm,
        Double fuelPercentage) {
}
