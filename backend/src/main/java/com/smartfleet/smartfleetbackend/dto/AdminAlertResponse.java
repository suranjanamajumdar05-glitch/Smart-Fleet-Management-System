package com.smartfleet.smartfleetbackend.dto;

import java.time.LocalDateTime;

public record AdminAlertResponse(
        String id,
        String type,
        String title,
        String message,
        Long tripId,
        LocalDateTime occurredAt,
        String driverName,
        String vehicleCode,
        String registrationNumber) {
}
