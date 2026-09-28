package com.smartfleet.smartfleetbackend.dto;

import java.time.LocalDateTime;

public record TripHistoryResponse(
        Long tripId,
        String status,
        LocalDateTime startTime,
        LocalDateTime endTime,
        String origin,
        String destination,
        Long assignmentId,
        Long driverId,
        String driverCode,
        String driverName,
        Long vehicleId,
        String vehicleCode,
        String registrationNumber) {
}
