package com.smartfleet.smartfleetbackend.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "trips")
public class Trip {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long tripId;

    @ManyToOne
    @JoinColumn(name = "vehicle_id", nullable = false)
    private Vehicle vehicle;

    @ManyToOne
    @JoinColumn(name = "driver_id", nullable = false)
    private Driver driver;

    @ManyToOne
    @JoinColumn(name = "assignment_id", nullable = false)
    private DriverVehicleAssignment assignment;

    private String origin;

    private Double originLatitude;

    private Double originLongitude;

    private String destination;

    private Double destinationLatitude;

    private Double destinationLongitude;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private String status;

    private Double plannedDistanceKm;

    private Double actualDistanceKm;

    private LocalDateTime createdAt;
    private Long routeDistanceMeters;

    private Long routeDurationSeconds;

    @Column(columnDefinition = "TEXT")
    private String routePolyline;

    @Column(columnDefinition = "TEXT")
    private String routeAnalysisJson;

    public Trip() {
    }

    public Long getTripId() {
        return tripId;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public void setVehicle(Vehicle vehicle) {
        this.vehicle = vehicle;
    }

    public Driver getDriver() {
        return driver;
    }

    public void setDriver(Driver driver) {
        this.driver = driver;
    }

    public DriverVehicleAssignment getAssignment() {
        return assignment;
    }

    public void setAssignment(DriverVehicleAssignment assignment) {
        this.assignment = assignment;
    }

    public String getOrigin() {
        return origin;
    }

    public void setOrigin(String origin) {
        this.origin = origin;
    }

    public Double getOriginLatitude() {
        return originLatitude;
    }

    public void setOriginLatitude(Double originLatitude) {
        this.originLatitude = originLatitude;
    }

    public Double getOriginLongitude() {
        return originLongitude;
    }

    public void setOriginLongitude(Double originLongitude) {
        this.originLongitude = originLongitude;
    }

    public String getDestination() {
        return destination;
    }

    public void setDestination(String destination) {
        this.destination = destination;
    }

    public Double getDestinationLatitude() {
        return destinationLatitude;
    }

    public void setDestinationLatitude(Double destinationLatitude) {
        this.destinationLatitude = destinationLatitude;
    }

    public Double getDestinationLongitude() {
        return destinationLongitude;
    }

    public void setDestinationLongitude(Double destinationLongitude) {
        this.destinationLongitude = destinationLongitude;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public void setEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Double getPlannedDistanceKm() {
        return plannedDistanceKm;
    }

    public void setPlannedDistanceKm(Double plannedDistanceKm) {
        this.plannedDistanceKm = plannedDistanceKm;
    }

    public Double getActualDistanceKm() {
        return actualDistanceKm;
    }

    public void setActualDistanceKm(Double actualDistanceKm) {
        this.actualDistanceKm = actualDistanceKm;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
    public Long getRouteDistanceMeters() {
        return routeDistanceMeters;
    }

    public void setRouteDistanceMeters(Long routeDistanceMeters) {
        this.routeDistanceMeters = routeDistanceMeters;
    }

    public Long getRouteDurationSeconds() {
        return routeDurationSeconds;
    }

    public void setRouteDurationSeconds(Long routeDurationSeconds) {
        this.routeDurationSeconds = routeDurationSeconds;
    }

    public String getRoutePolyline() {
        return routePolyline;
    }

    public void setRoutePolyline(String routePolyline) {
        this.routePolyline = routePolyline;
    }

    public String getRouteAnalysisJson() {
        return routeAnalysisJson;
    }

    public void setRouteAnalysisJson(String routeAnalysisJson) {
        this.routeAnalysisJson = routeAnalysisJson;
    }
}
