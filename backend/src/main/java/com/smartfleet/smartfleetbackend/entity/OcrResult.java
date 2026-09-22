package com.smartfleet.smartfleetbackend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "ocr_result")
public class OcrResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long ocrResultId;

    /*
     * One complete dashboard image = one Evidence record.
     * This OcrResult stores the analysis performed on that evidence.
     *
     * The analysis can contain:
     * - OCR results
     * - Computer Vision results
     * - Combined results
     */
    @OneToOne
    @JoinColumn(name = "evidence_id", nullable = false, unique = true)
    private Evidence evidence;

    /*
     * Main readings that we currently want directly accessible.
     */
    private String extractedOdometerReading;

    private String extractedSpeedReading;

    private String extractedFuelLevel;

    /*
     * Complete raw text detected by OCR.
     *
     * Example:
     * "15432 45 km/h RPM 1800 ..."
     */
    @Column(columnDefinition = "TEXT")
    private String rawText;

    /*
     * Flexible JSON/Text field for all additional dashboard
     * information detected by OCR and Computer Vision.
     *
     * Example:
     *
     * {
     *   "odometer": "15432",
     *   "speed": "45",
     *   "fuelLevel": "65",
     *   "rpm": "1800",
     *   "tripMeter": "125.4",
     *   "temperature": "90",
     *   "warningLights": [],
     *   "ocrConfidence": 0.95,
     *   "cvConfidence": 0.91
     * }
     */
    @Column(columnDefinition = "TEXT")
    private String extractedDataJson;

    /*
     * Overall confidence of the final combined analysis.
     *
     * Example: 0.93
     */
    private Double confidenceScore;

    /*
     * Confidence specifically from OCR processing.
     */
    private Double ocrConfidenceScore;

    /*
     * Confidence specifically from Computer Vision processing.
     */
    private Double cvConfidenceScore;

    /*
     * When the image was processed by the analysis service.
     */
    private LocalDateTime processedAt;

    /*
     * Example:
     * PENDING
     * PROCESSING
     * PROCESSED
     * FAILED
     */
    private String status;

    public OcrResult() {
    }

    public Long getOcrResultId() {
        return ocrResultId;
    }

    public Evidence getEvidence() {
        return evidence;
    }

    public void setEvidence(Evidence evidence) {
        this.evidence = evidence;
    }

    public String getExtractedOdometerReading() {
        return extractedOdometerReading;
    }

    public void setExtractedOdometerReading(String extractedOdometerReading) {
        this.extractedOdometerReading = extractedOdometerReading;
    }

    public String getExtractedSpeedReading() {
        return extractedSpeedReading;
    }

    public void setExtractedSpeedReading(String extractedSpeedReading) {
        this.extractedSpeedReading = extractedSpeedReading;
    }

    public String getExtractedFuelLevel() {
        return extractedFuelLevel;
    }

    public void setExtractedFuelLevel(String extractedFuelLevel) {
        this.extractedFuelLevel = extractedFuelLevel;
    }

    public String getRawText() {
        return rawText;
    }

    public void setRawText(String rawText) {
        this.rawText = rawText;
    }

    public String getExtractedDataJson() {
        return extractedDataJson;
    }

    public void setExtractedDataJson(String extractedDataJson) {
        this.extractedDataJson = extractedDataJson;
    }

    public Double getConfidenceScore() {
        return confidenceScore;
    }

    public void setConfidenceScore(Double confidenceScore) {
        this.confidenceScore = confidenceScore;
    }

    public Double getOcrConfidenceScore() {
        return ocrConfidenceScore;
    }

    public void setOcrConfidenceScore(Double ocrConfidenceScore) {
        this.ocrConfidenceScore = ocrConfidenceScore;
    }

    public Double getCvConfidenceScore() {
        return cvConfidenceScore;
    }

    public void setCvConfidenceScore(Double cvConfidenceScore) {
        this.cvConfidenceScore = cvConfidenceScore;
    }

    public LocalDateTime getProcessedAt() {
        return processedAt;
    }

    public void setProcessedAt(LocalDateTime processedAt) {
        this.processedAt = processedAt;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}