package com.smartfleet.smartfleetbackend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record DriverCreateRequest(
        @NotBlank @Size(max = 255) String driverCode,
        @NotBlank @Size(max = 255) String fullName,
        @Size(max = 255) String licenseNumber,
        LocalDate licenseExpiry,
        @Size(max = 255) String phone,
        @Size(max = 255) String address,
        LocalDate joiningDate,
        @Size(max = 255) String status) {
}
