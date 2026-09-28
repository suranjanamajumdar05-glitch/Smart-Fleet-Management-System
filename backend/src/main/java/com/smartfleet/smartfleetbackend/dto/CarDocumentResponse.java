package com.smartfleet.smartfleetbackend.dto;

import java.time.LocalDateTime;

public record CarDocumentResponse(
        Long documentId,
        Long vehicleId,
        String documentType,
        String displayName,
        boolean uploaded,
        String originalFilename,
        Long fileSizeBytes,
        LocalDateTime uploadedAt,
        String contentUrl) {
}
