package com.smartfleet.smartfleetbackend.Repository;

import com.smartfleet.smartfleetbackend.entity.OcrResult;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OcrResultRepository
        extends JpaRepository<OcrResult, Long> {

    Optional<OcrResult> findByEvidence_EvidenceId(Long evidenceId);
}