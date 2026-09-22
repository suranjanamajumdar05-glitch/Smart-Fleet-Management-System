package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.DriverRepository;
import com.smartfleet.smartfleetbackend.Repository.DriverVehicleAssignmentRepository;
import com.smartfleet.smartfleetbackend.Repository.VehicleRepository;
import com.smartfleet.smartfleetbackend.entity.Driver;
import com.smartfleet.smartfleetbackend.entity.DriverVehicleAssignment;
import com.smartfleet.smartfleetbackend.entity.Vehicle;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class DriverVehicleAssignmentService {

    private final DriverVehicleAssignmentRepository assignmentRepository;
    private final DriverRepository driverRepository;
    private final VehicleRepository vehicleRepository;

    public DriverVehicleAssignmentService(
            DriverVehicleAssignmentRepository assignmentRepository,
            DriverRepository driverRepository,
            VehicleRepository vehicleRepository) {

        this.assignmentRepository = assignmentRepository;
        this.driverRepository = driverRepository;
        this.vehicleRepository = vehicleRepository;
    }

    public DriverVehicleAssignment createAssignment(
            Long driverId,
            Long vehicleId) {

        Driver driver = driverRepository.findById(driverId)
                .orElseThrow(() -> new RuntimeException("Driver not found"));

        Vehicle vehicle = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new RuntimeException("Vehicle not found"));

        if (!"ACTIVE".equalsIgnoreCase(driver.getStatus())) {
            throw new RuntimeException("Driver is not active");
        }

        if (!"ACTIVE".equalsIgnoreCase(vehicle.getStatus())) {
            throw new RuntimeException("Vehicle is not active");
        }

        LocalDate today = LocalDate.now();

        if (assignmentRepository
                .findByDriver_DriverIdAndAssignedDate(driverId, today)
                .isPresent()) {

            throw new RuntimeException(
                    "Driver already has an assignment for today");
        }

        DriverVehicleAssignment assignment =
                new DriverVehicleAssignment();

        assignment.setDriver(driver);
        assignment.setVehicle(vehicle);
        assignment.setAssignedDate(today);
        assignment.setStartTime(LocalDateTime.now());
        assignment.setStatus("ACTIVE");
        assignment.setAssignmentSource("QR_SCAN");

        return assignmentRepository.save(assignment);
    }

    public List<DriverVehicleAssignment> getAllAssignments() {
        return assignmentRepository.findAll();
    }

    public List<DriverVehicleAssignment> getDriverAssignments(
            Long driverId) {

        return assignmentRepository
                .findByDriver_DriverId(driverId);
    }
}
