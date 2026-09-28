package com.smartfleet.smartfleetbackend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "fuel_anomalies", uniqueConstraints = @UniqueConstraint(columnNames = "trip_id"))
public class FuelAnomaly {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long fuelAnomalyId;

    @OneToOne
    @JoinColumn(name = "trip_id", nullable = false, unique = true)
    private Trip trip;

    @ManyToOne
    @JoinColumn(name = "assignment_id", nullable = false)
    private DriverVehicleAssignment assignment;

    @ManyToOne
    @JoinColumn(name = "driver_id", nullable = false)
    private Driver driver;

    @ManyToOne
    @JoinColumn(name = "vehicle_id", nullable = false)
    private Vehicle vehicle;

    private Double distanceKm;
    private Double fuelConsumedLiters;
    private Double expectedFuelLiters;
    private Double expectedMileageKmPerLiter;
    private Double observedMileageKmPerLiter;
    private Double excessFuelLiters;
    private String status;
    private LocalDateTime createdAt;

    public Long getFuelAnomalyId() { return fuelAnomalyId; }
    public Trip getTrip() { return trip; }
    public void setTrip(Trip trip) { this.trip = trip; }
    public DriverVehicleAssignment getAssignment() { return assignment; }
    public void setAssignment(DriverVehicleAssignment assignment) { this.assignment = assignment; }
    public Driver getDriver() { return driver; }
    public void setDriver(Driver driver) { this.driver = driver; }
    public Vehicle getVehicle() { return vehicle; }
    public void setVehicle(Vehicle vehicle) { this.vehicle = vehicle; }
    public Double getDistanceKm() { return distanceKm; }
    public void setDistanceKm(Double distanceKm) { this.distanceKm = distanceKm; }
    public Double getFuelConsumedLiters() { return fuelConsumedLiters; }
    public void setFuelConsumedLiters(Double fuelConsumedLiters) { this.fuelConsumedLiters = fuelConsumedLiters; }
    public Double getExpectedFuelLiters() { return expectedFuelLiters; }
    public void setExpectedFuelLiters(Double expectedFuelLiters) { this.expectedFuelLiters = expectedFuelLiters; }
    public Double getExpectedMileageKmPerLiter() { return expectedMileageKmPerLiter; }
    public void setExpectedMileageKmPerLiter(Double expectedMileageKmPerLiter) { this.expectedMileageKmPerLiter = expectedMileageKmPerLiter; }
    public Double getObservedMileageKmPerLiter() { return observedMileageKmPerLiter; }
    public void setObservedMileageKmPerLiter(Double observedMileageKmPerLiter) { this.observedMileageKmPerLiter = observedMileageKmPerLiter; }
    public Double getExcessFuelLiters() { return excessFuelLiters; }
    public void setExcessFuelLiters(Double excessFuelLiters) { this.excessFuelLiters = excessFuelLiters; }
    @Transient
    public Double getDeviationPercentage() {
        if (expectedFuelLiters == null || expectedFuelLiters <= 0 || fuelConsumedLiters == null) return null;
        double deviation = (fuelConsumedLiters - expectedFuelLiters) / expectedFuelLiters * 100.0;
        return Double.isFinite(deviation) ? Math.round(deviation * 100.0) / 100.0 : null;
    }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
