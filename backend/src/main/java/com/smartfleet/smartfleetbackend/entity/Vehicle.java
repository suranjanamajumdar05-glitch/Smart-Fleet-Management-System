package com.smartfleet.smartfleetbackend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "vehicles")
public class Vehicle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long vehicleId;

    @Column(unique = true, nullable = false)
    private String vehicleCode;

    @Column(unique = true, nullable = false)
    private String registrationNumber;

    private String manufacturer;
    private String model;
    private Integer manufactureYear;
    private String fuelType;
    private Double fuelTankCapacity;
    private Double manufacturerMileage;
    private Double ownerExpectedMileage;
    private String status;
    private LocalDateTime createdAt;

    public Vehicle() {
    }
    public Long getVehicleId() {
        return vehicleId;
    }

    public String getVehicleCode() {
        return vehicleCode;
    }

    public void setVehicleCode(String vehicleCode) {
        this.vehicleCode = vehicleCode;
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public void setRegistrationNumber(String registrationNumber) {
        this.registrationNumber = registrationNumber;
    }

    public String getManufacturer() {
        return manufacturer;
    }

    public void setManufacturer(String manufacturer) {
        this.manufacturer = manufacturer;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public Integer getManufactureYear() {
        return manufactureYear;
    }

    public void setManufactureYear(Integer manufactureYear) {
        this.manufactureYear = manufactureYear;
    }

    public String getFuelType() {
        return fuelType;
    }

    public void setFuelType(String fuelType) {
        this.fuelType = fuelType;
    }

    public Double getFuelTankCapacity() {
        return fuelTankCapacity;
    }

    public void setFuelTankCapacity(Double fuelTankCapacity) {
        this.fuelTankCapacity = fuelTankCapacity;
    }

    public Double getManufacturerMileage() {
        return manufacturerMileage;
    }

    public void setManufacturerMileage(Double manufacturerMileage) {
        this.manufacturerMileage = manufacturerMileage;
    }

    public Double getOwnerExpectedMileage() {
        return ownerExpectedMileage;
    }

    public void setOwnerExpectedMileage(Double ownerExpectedMileage) {
        this.ownerExpectedMileage = ownerExpectedMileage;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
    // getters and setters
}