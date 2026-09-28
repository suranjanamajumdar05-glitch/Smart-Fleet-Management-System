package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.EvidenceRepository;
import com.smartfleet.smartfleetbackend.Repository.DashboardReadingRepository;
import com.smartfleet.smartfleetbackend.dto.AdminEvidenceResponse;
import com.smartfleet.smartfleetbackend.entity.DashboardReading;
import com.smartfleet.smartfleetbackend.entity.Evidence;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AdminEvidenceService {
    private final EvidenceRepository evidenceRepository;
    private final DashboardReadingRepository dashboardReadingRepository;

    public AdminEvidenceService(EvidenceRepository evidenceRepository, DashboardReadingRepository dashboardReadingRepository) {
        this.evidenceRepository = evidenceRepository;
        this.dashboardReadingRepository = dashboardReadingRepository;
    }

    @Transactional(readOnly = true)
    public List<AdminEvidenceResponse> getAllEvidence() {
        return evidenceRepository.findAllByOrderByUploadedAtDesc().stream()
                .map(this::toResponse)
                .toList();
    }

    private AdminEvidenceResponse toResponse(Evidence evidence) {
        DashboardReading reading = dashboardReadingRepository
                .findFirstByEvidence_EvidenceIdOrderByRecordedAtDesc(evidence.getEvidenceId()).orElse(null);
        return new AdminEvidenceResponse(
                evidence.getEvidenceId(),
                evidence.getTrip().getTripId(),
                evidence.getTrip().getStatus(),
                evidence.getEvidenceType(),
                evidence.getStatus(),
                evidence.getCapturedAt(),
                evidence.getUploadedAt(),
                evidence.getLatitude(),
                evidence.getLongitude(),
                evidence.getFileUrl(),
                evidence.getDriver().getFullName(),
                evidence.getDriver().getDriverCode(),
                evidence.getVehicle().getVehicleCode(),
                evidence.getVehicle().getRegistrationNumber(),
                value(evidence.getOdometerKm(), reading == null ? null : reading.getOdometerKm()),
                value(evidence.getFuelLevelPercent(), reading == null ? null : reading.getFuelLevelPercent()),
                reading == null ? "MISSING" : "DEMO");
    }

    private String value(Double evidenceValue, Double dashboardValue) {
        Double value = evidenceValue == null ? dashboardValue : evidenceValue;
        return value == null ? null : Double.toString(value);
    }
}
