package com.smartfleet.smartfleetbackend.dto;

import java.util.List;

public class DriverDashboardDto {

    private Long driverId;
    private String driverCode;
    private String driverName;
    private String driverStatus;

    private Long currentVehicleId;
    private String currentVehicleNumber;

    private TripSummaryDto currentTrip;

    private List<TripSummaryDto> recentTrips;

    public DriverDashboardDto() {
    }

    public Long getDriverId() {
        return driverId;
    }

    public void setDriverId(Long driverId) {
        this.driverId = driverId;
    }

    public String getDriverCode() {
        return driverCode;
    }

    public void setDriverCode(String driverCode) {
        this.driverCode = driverCode;
    }

    public String getDriverName() {
        return driverName;
    }

    public void setDriverName(String driverName) {
        this.driverName = driverName;
    }

    public String getDriverStatus() {
        return driverStatus;
    }

    public void setDriverStatus(String driverStatus) {
        this.driverStatus = driverStatus;
    }

    public Long getCurrentVehicleId() {
        return currentVehicleId;
    }

    public void setCurrentVehicleId(Long currentVehicleId) {
        this.currentVehicleId = currentVehicleId;
    }

    public String getCurrentVehicleNumber() {
        return currentVehicleNumber;
    }

    public void setCurrentVehicleNumber(String currentVehicleNumber) {
        this.currentVehicleNumber = currentVehicleNumber;
    }

    public TripSummaryDto getCurrentTrip() {
        return currentTrip;
    }

    public void setCurrentTrip(TripSummaryDto currentTrip) {
        this.currentTrip = currentTrip;
    }

    public List<TripSummaryDto> getRecentTrips() {
        return recentTrips;
    }

    public void setRecentTrips(List<TripSummaryDto> recentTrips) {
        this.recentTrips = recentTrips;
    }
}