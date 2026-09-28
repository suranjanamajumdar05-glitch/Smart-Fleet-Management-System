package com.smartfleet.smartfleetbackend.Repository;

import com.smartfleet.smartfleetbackend.entity.FuelAnomaly;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface FuelAnomalyRepository extends JpaRepository<FuelAnomaly, Long> {
    Optional<FuelAnomaly> findByTrip_TripId(Long tripId);
    List<FuelAnomaly> findAllByOrderByCreatedAtDesc();
}
