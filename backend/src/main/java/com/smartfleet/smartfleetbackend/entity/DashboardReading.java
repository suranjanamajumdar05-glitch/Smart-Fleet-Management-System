package com.smartfleet.smartfleetbackend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "dashboard_readings")
public class DashboardReading {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "dashboard_reading_id")
    private Long dashboardReadingId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evidence_id", nullable = false)
    private Evidence evidence;

    @Column(name = "estimated_fuel_liters")
    private Double estimatedFuelLiters;

    @Column(name = "fuel_level_percent")
    private Double fuelLevelPercent;

    @Column(name = "odometer_km")
    private Double odometerKm;

    @Column(name = "reading_source")
    private String readingSource;

    @Column(name = "recorded_at")
    private LocalDateTime recordedAt;

    @Column(name = "speed_kmh")
    private Double speedKmh;

    public Long getDashboardReadingId() { return dashboardReadingId; }
    public Evidence getEvidence() { return evidence; }
    public void setEvidence(Evidence evidence) { this.evidence = evidence; }
    public Double getEstimatedFuelLiters() { return estimatedFuelLiters; }
    public void setEstimatedFuelLiters(Double estimatedFuelLiters) { this.estimatedFuelLiters = estimatedFuelLiters; }
    public Double getFuelLevelPercent() { return fuelLevelPercent; }
    public void setFuelLevelPercent(Double fuelLevelPercent) { this.fuelLevelPercent = fuelLevelPercent; }
    public Double getOdometerKm() { return odometerKm; }
    public void setOdometerKm(Double odometerKm) { this.odometerKm = odometerKm; }
    public String getReadingSource() { return readingSource; }
    public void setReadingSource(String readingSource) { this.readingSource = readingSource; }
    public LocalDateTime getRecordedAt() { return recordedAt; }
    public void setRecordedAt(LocalDateTime recordedAt) { this.recordedAt = recordedAt; }
    public Double getSpeedKmh() { return speedKmh; }
    public void setSpeedKmh(Double speedKmh) { this.speedKmh = speedKmh; }
}
