package com.smartfleet.smartfleetbackend.Repository;

import com.smartfleet.smartfleetbackend.entity.DashboardReading;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DashboardReadingRepository extends JpaRepository<DashboardReading, Long> {
    Optional<DashboardReading> findFirstByEvidence_EvidenceIdOrderByRecordedAtDesc(Long evidenceId);
}
