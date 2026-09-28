package com.smartfleet.smartfleetbackend.dto;

import com.smartfleet.smartfleetbackend.entity.Driver;

import java.time.LocalDate;

public record DriverResponse(
        Long driverId,
        Long userId,
        String username,
        String driverCode,
        String fullName,
        String licenseNumber,
        LocalDate licenseExpiry,
        String phone,
        String address,
        LocalDate joiningDate,
        String status) {

    public static DriverResponse from(Driver driver) {
        return new DriverResponse(
                driver.getDriverId(),
                driver.getUser().getUserId(),
                driver.getUser().getUsername(),
                driver.getDriverCode(),
                driver.getFullName(),
                driver.getLicenseNumber(),
                driver.getLicenseExpiry(),
                driver.getPhone(),
                driver.getAddress(),
                driver.getJoiningDate(),
                driver.getStatus());
    }
}
