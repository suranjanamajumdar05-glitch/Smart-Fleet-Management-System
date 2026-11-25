package com.smartfleet.smartfleetbackend.Repository;

import com.smartfleet.smartfleetbackend.entity.DriverVehicleAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DriverVehicleAssignmentRepository
        extends JpaRepository<DriverVehicleAssignment, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from DriverVehicleAssignment a where a.assignmentId = :assignmentId")
    Optional<DriverVehicleAssignment> findByIdForUpdate(@Param("assignmentId") Long assignmentId);

    List<DriverVehicleAssignment> findByDriver_DriverId(Long driverId);

    List<DriverVehicleAssignment> findByVehicle_VehicleId(Long vehicleId);

    Optional<DriverVehicleAssignment> findByDriver_DriverIdAndAssignedDate(
            Long driverId,
            LocalDate assignedDate
    );

    Optional<DriverVehicleAssignment> findByDriver_DriverIdAndStatus(
            Long driverId,
            String status
    );

    Optional<DriverVehicleAssignment>
    findByDriver_DriverIdAndAssignedDateAndStatus(
            Long driverId,
            LocalDate assignedDate,
            String status
    );

    Optional<DriverVehicleAssignment>
    findByVehicle_VehicleIdAndAssignedDateAndStatus(
            Long vehicleId,
            LocalDate assignedDate,
            String status
    );

    Optional<DriverVehicleAssignment> findByVehicle_VehicleIdAndStatus(
            Long vehicleId,
            String status
    );
}
