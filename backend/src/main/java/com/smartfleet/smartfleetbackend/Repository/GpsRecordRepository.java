package com.smartfleet.smartfleetbackend.Repository;

import com.smartfleet.smartfleetbackend.entity.GpsRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.List;

public interface GpsRecordRepository extends JpaRepository<GpsRecord, Long> {

    List<GpsRecord> findByTrip_TripId(Long tripId);

    List<GpsRecord> findByVehicle_VehicleId(Long vehicleId);
    Optional<GpsRecord> findTopByTrip_TripIdOrderByRecordedAtDesc(Long tripId);
}