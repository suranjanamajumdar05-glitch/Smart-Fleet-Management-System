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

    public OcrResult saveOcrResult(
            Long evidenceId,
            String extractedOdometerReading,
            String extractedSpeedReading,
            String extractedFuelLevel,
            String rawText,
            String extractedDataJson,
            Double confidenceScore,
            Double ocrConfidenceScore,
            Double cvConfidenceScore,
            String status) {

        Evidence evidence =
                evidenceRepository.findById(evidenceId)
                        .orElseThrow(() ->
                                new RuntimeException("Evidence not found"));

        String evidenceType = evidence.getEvidenceType();

        if (!"START_DASHBOARD".equalsIgnoreCase(evidenceType)
                && !"END_DASHBOARD".equalsIgnoreCase(evidenceType)) {

            throw new RuntimeException(
                    "OCR analysis is only supported for dashboard evidence");
        }

        OcrResult ocrResult =
                ocrResultRepository
                        .findByEvidence_EvidenceId(evidenceId)
                        .orElse(new OcrResult());

        ocrResult.setEvidence(evidence);

        ocrResult.setExtractedOdometerReading(
                extractedOdometerReading);

        ocrResult.setExtractedSpeedReading(
                extractedSpeedReading);

        ocrResult.setExtractedFuelLevel(
                extractedFuelLevel);

        ocrResult.setRawText(rawText);

        ocrResult.setExtractedDataJson(
                extractedDataJson);

        ocrResult.setConfidenceScore(
                confidenceScore);

        ocrResult.setOcrConfidenceScore(
                ocrConfidenceScore);

        ocrResult.setCvConfidenceScore(
                cvConfidenceScore);

        ocrResult.setProcessedAt(
                LocalDateTime.now());

        if (status == null || status.isBlank()) {
            ocrResult.setStatus("PROCESSED");
        } else {
            ocrResult.setStatus(status);
        }

        return ocrResultRepository.save(ocrResult);
    }

    public OcrResult getOcrResult(Long evidenceId) {

        return ocrResultRepository
                .findByEvidence_EvidenceId(evidenceId)
                .orElseThrow(() ->
                        new RuntimeException("OCR result not found"));
    }

    public OcrResult saveVerifiedDashboardReadings(
            Evidence evidence,
            double odometerKm,
            double fuelPercentage) {
        return saveDashboardReadings(evidence, odometerKm, fuelPercentage, "ROBOFLOW_WORKFLOW");
    }

    public OcrResult saveDashboardReadings(
            Evidence evidence,
            double odometerKm,
            double fuelPercentage,
            String source) {
        OcrResult result = new OcrResult();
        result.setEvidence(evidence);
        result.setExtractedOdometerReading(Double.toString(odometerKm));
        result.setExtractedFuelLevel(Double.toString(fuelPercentage));
        result.setExtractedDataJson("{\"odometerKm\":" + odometerKm
                + ",\"fuelPercentage\":" + fuelPercentage
                + ",\"source\":\"" + source + "\"}");
        result.setProcessedAt(LocalDateTime.now());
        result.setStatus("VERIFIED");
        return ocrResultRepository.saveAndFlush(result);
    }
}
