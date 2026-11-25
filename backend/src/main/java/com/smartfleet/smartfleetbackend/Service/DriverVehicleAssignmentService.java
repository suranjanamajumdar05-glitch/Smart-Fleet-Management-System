package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.DriverRepository;
import com.smartfleet.smartfleetbackend.Repository.DriverVehicleAssignmentRepository;
import com.smartfleet.smartfleetbackend.Repository.VehicleRepository;
import com.smartfleet.smartfleetbackend.Repository.VehicleQrCodeRepository;
import com.smartfleet.smartfleetbackend.entity.Driver;
import com.smartfleet.smartfleetbackend.entity.DriverVehicleAssignment;
import com.smartfleet.smartfleetbackend.entity.Vehicle;
import com.smartfleet.smartfleetbackend.entity.VehicleQrCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class DriverVehicleAssignmentService {

    private final DriverVehicleAssignmentRepository assignmentRepository;
    private final DriverRepository driverRepository;
    private final VehicleRepository vehicleRepository;
    private final VehicleQrCodeRepository vehicleQrCodeRepository;

    public DriverVehicleAssignmentService(
            DriverVehicleAssignmentRepository assignmentRepository,
            DriverRepository driverRepository,
            VehicleRepository vehicleRepository,
            VehicleQrCodeRepository vehicleQrCodeRepository) {

        this.assignmentRepository = assignmentRepository;
        this.driverRepository = driverRepository;
        this.vehicleRepository = vehicleRepository;
        this.vehicleQrCodeRepository = vehicleQrCodeRepository;
    }

    @Transactional
    public DriverVehicleAssignment createAssignment(
            Long driverId,
            Long vehicleId) {

        Driver driver = driverRepository.findById(driverId)
                .orElseThrow(() ->
                        new RuntimeException("Driver not found"));

        Vehicle vehicle = vehicleRepository.findById(vehicleId)
                .orElseThrow(() ->
                        new RuntimeException("Vehicle not found"));

        validateDriverAndVehicle(driver, vehicle);
        return createAssignmentRecord(driver, vehicle);
    }

    @Transactional
    public DriverVehicleAssignment createAssignmentByQr(
            Long driverId,
            Long selectedVehicleId,
            String qrIdentifier) {

        Driver driver = driverRepository.findById(driverId)
                .orElseThrow(() ->
                        new RuntimeException("Driver not found"));

        VehicleQrCode qrCode =
                vehicleQrCodeRepository
                        .findByQrIdentifier(qrIdentifier)
                        .orElseThrow(() ->
                                new RuntimeException("QR code not found"));

        if (!"ACTIVE".equalsIgnoreCase(qrCode.getStatus())) {
            throw new RuntimeException("QR code is not active");
        }

        Vehicle vehicle = qrCode.getVehicle();

        if (vehicle == null) {
            throw new RuntimeException(
                    "No vehicle is linked to this QR code");
        }

        if (selectedVehicleId == null
                || !selectedVehicleId.equals(vehicle.getVehicleId())) {
            throw new RuntimeException(
                    "Scanned QR does not belong to the selected vehicle");
        }

        validateDriverAndVehicle(driver, vehicle);

        var existingAssignment = assignmentRepository
                .findByDriver_DriverIdAndStatus(
                        driver.getDriverId(),
                        "ACTIVE");

        if (existingAssignment.isPresent()) {
            DriverVehicleAssignment existing = existingAssignment.get();
            boolean sameVehicle = existing.getVehicle() != null
                    && existing.getVehicle().getVehicleId()
                    .equals(vehicle.getVehicleId());

            if (sameVehicle) {
                return existing;
            }

            throw new RuntimeException("Driver already has an active assignment for today");
        }

        return createAssignmentRecord(driver, vehicle);
    }

    private void validateDriverAndVehicle(
            Driver driver,
            Vehicle vehicle) {

        if (!"ACTIVE".equalsIgnoreCase(driver.getStatus())) {
            throw new RuntimeException("Driver is not active");
        }

        if (!"ACTIVE".equalsIgnoreCase(vehicle.getStatus())) {
            throw new RuntimeException("Vehicle is not active");
        }
    }

    private DriverVehicleAssignment createAssignmentRecord(
            Driver driver,
            Vehicle vehicle) {

        LocalDate today = LocalDate.now();

        if (assignmentRepository
                .findByDriver_DriverIdAndStatus(
                        driver.getDriverId(),
                        "ACTIVE")
                .isPresent()) {

            throw new RuntimeException(
                    "Driver already has an active assignment for today");
        }

        if (assignmentRepository
                .findByVehicle_VehicleIdAndStatus(
                        vehicle.getVehicleId(),
                        "ACTIVE")
                .isPresent()) {

            throw new RuntimeException(
                    "Vehicle is already assigned to another driver today");
        }

        DriverVehicleAssignment assignment =
                new DriverVehicleAssignment();

        assignment.setDriver(driver);
        assignment.setVehicle(vehicle);
        assignment.setAssignedDate(today);
        assignment.setStartTime(LocalDateTime.now());
        assignment.setEndTime(null);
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
