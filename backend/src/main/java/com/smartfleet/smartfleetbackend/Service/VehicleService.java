package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.VehicleRepository;
import com.smartfleet.smartfleetbackend.entity.Vehicle;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class VehicleService {

    private final VehicleRepository vehicleRepository;

    public VehicleService(VehicleRepository vehicleRepository) {
        this.vehicleRepository = vehicleRepository;
    }

    public Vehicle addVehicle(Vehicle vehicle) {
        vehicle.setCreatedAt(LocalDateTime.now());
        return vehicleRepository.save(vehicle);
    }

    public List<Vehicle> getAllVehicles() {
        return vehicleRepository.findAll();
    }

    public Vehicle updateVehicle(Long id, Vehicle vehicle) {
        Vehicle existingVehicle = vehicleRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Vehicle not found"));

        existingVehicle.setVehicleCode(vehicle.getVehicleCode());
        existingVehicle.setRegistrationNumber(vehicle.getRegistrationNumber());
        existingVehicle.setManufacturer(vehicle.getManufacturer());
        existingVehicle.setModel(vehicle.getModel());
        existingVehicle.setManufactureYear(vehicle.getManufactureYear());
        existingVehicle.setFuelType(vehicle.getFuelType());
        existingVehicle.setFuelTankCapacity(vehicle.getFuelTankCapacity());
        existingVehicle.setManufacturerMileage(vehicle.getManufacturerMileage());
        existingVehicle.setOwnerExpectedMileage(vehicle.getOwnerExpectedMileage());
        existingVehicle.setStatus(vehicle.getStatus());

        return vehicleRepository.save(existingVehicle);
    }

    public void deleteVehicle(Long id) {
        vehicleRepository.deleteById(id);
    }
}