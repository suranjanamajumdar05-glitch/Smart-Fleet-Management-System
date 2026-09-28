package com.smartfleet.smartfleetbackend.Repository;

import com.smartfleet.smartfleetbackend.entity.Trip;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.Collection;

public interface TripRepository extends JpaRepository<Trip, Long> {

    List<Trip> findByDriver_DriverId(Long driverId);

    List<Trip> findByStatusIgnoreCase(String status);

    List<Trip> findByVehicle_VehicleId(Long vehicleId);

    List<Trip> findByAssignment_AssignmentId(Long assignmentId);

    Optional<Trip> findByAssignment_AssignmentIdAndStatus(
            Long assignmentId,
            String status
    );
    List<Trip> findByAssignment_AssignmentIdAndStatusIn(Long assignmentId, Collection<String> statuses);
    List<Trip> findTop5ByDriver_DriverIdOrderByStartTimeDesc(Long driverId);
}
