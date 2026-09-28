package com.smartfleet.smartfleetbackend.dto;

import java.time.LocalDateTime;

public record AdminEvidenceResponse(
        Long evidenceId,
        Long tripId,
        String tripStatus,
        String evidenceType,
        String evidenceStatus,
        LocalDateTime capturedAt,
        LocalDateTime uploadedAt,
        Double latitude,
        Double longitude,
        String fileUrl,
        String driverName,
        String driverCode,
        String vehicleCode,
        String registrationNumber,
        String odometerReading,
        String fuelLevel,
        String analysisStatus) {
}
