package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.EvidenceRepository;
import com.smartfleet.smartfleetbackend.Repository.OcrResultRepository;
import com.smartfleet.smartfleetbackend.entity.Evidence;
import com.smartfleet.smartfleetbackend.entity.OcrResult;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class OcrResultService {

    private final OcrResultRepository ocrResultRepository;
    private final EvidenceRepository evidenceRepository;

    public OcrResultService(
            OcrResultRepository ocrResultRepository,
            EvidenceRepository evidenceRepository) {

        this.ocrResultRepository = ocrResultRepository;
        this.evidenceRepository = evidenceRepository;
    }

    // ---------------------------------------------------------
    // SAVE OCR RESULT
    // ---------------------------------------------------------

    public OcrResult saveOcrResult(
            Long evidenceId,
            String extractedOdometerReading,
            String extractedFuelLevel,
            String rawText,
            Double confidenceScore,
            String status) {

        Evidence evidence =
                evidenceRepository.findById(evidenceId)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Evidence not found"));

        String evidenceType =
                evidence.getEvidenceType();

        boolean allowedType =
                "START_ODOMETER".equalsIgnoreCase(evidenceType)
                        || "END_ODOMETER".equalsIgnoreCase(evidenceType)
                        || "START_FUEL".equalsIgnoreCase(evidenceType)
                        || "END_FUEL".equalsIgnoreCase(evidenceType);

        if (!allowedType) {
            throw new RuntimeException(
                    "OCR is not supported for this evidence type");
        }

        OcrResult ocrResult =
                ocrResultRepository
                        .findByEvidence_EvidenceId(evidenceId)
                        .orElse(new OcrResult());

        ocrResult.setEvidence(evidence);
        ocrResult.setExtractedOdometerReading(
                extractedOdometerReading);
        ocrResult.setExtractedFuelLevel(
                extractedFuelLevel);
        ocrResult.setRawText(rawText);
        ocrResult.setConfidenceScore(confidenceScore);
        ocrResult.setProcessedAt(LocalDateTime.now());

        if (status == null || status.isBlank()) {
            ocrResult.setStatus("PROCESSED");
        } else {
            ocrResult.setStatus(status);
        }

        return ocrResultRepository.save(ocrResult);
    }

    // ---------------------------------------------------------
    // GET OCR RESULT
    // ---------------------------------------------------------

    public OcrResult getOcrResult(Long evidenceId) {

        return ocrResultRepository
                .findByEvidence_EvidenceId(evidenceId)
                .orElseThrow(() ->
                        new RuntimeException(
                                "OCR result not found"));
    }
}
