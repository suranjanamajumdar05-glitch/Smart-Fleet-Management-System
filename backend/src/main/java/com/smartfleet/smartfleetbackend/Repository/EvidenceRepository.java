package com.smartfleet.smartfleetbackend.Repository;

import com.smartfleet.smartfleetbackend.entity.Evidence;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EvidenceRepository extends JpaRepository<Evidence, Long> {

    List<Evidence> findByTrip_TripId(Long tripId);

    List<Evidence> findByDriver_DriverId(Long driverId);

    List<Evidence> findByVehicle_VehicleId(Long vehicleId);

    List<Evidence> findAllByOrderByUploadedAtDesc();

    List<Evidence> findByTrip_TripIdAndEvidenceType(
            Long tripId,
            String evidenceType
    );
}
