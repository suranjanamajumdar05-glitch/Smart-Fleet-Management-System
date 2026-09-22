package com.smartfleet.smartfleetbackend.Repository;

import com.smartfleet.smartfleetbackend.entity.DriverVehicleAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DriverVehicleAssignmentRepository
        extends JpaRepository<DriverVehicleAssignment, Long> {

    List<DriverVehicleAssignment> findByDriver_DriverId(Long driverId);

    List<DriverVehicleAssignment> findByVehicle_VehicleId(Long vehicleId);

    Optional<DriverVehicleAssignment> findByDriver_DriverIdAndAssignedDate(
            Long driverId,
            LocalDate assignedDate
    );
    Optional<DriverVehicleAssignment>
    findByDriver_DriverIdAndAssignedDateAndStatus(
            Long driverId,
            LocalDate assignedDate,
            String status
    );
}