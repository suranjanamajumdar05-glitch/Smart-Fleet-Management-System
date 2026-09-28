package com.smartfleet.smartfleetbackend.Controller;

import com.smartfleet.smartfleetbackend.Service.AdminEvidenceService;
import com.smartfleet.smartfleetbackend.dto.AdminEvidenceResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/evidence")
@PreAuthorize("hasRole('ADMIN')")
public class AdminEvidenceController {
    private final AdminEvidenceService evidenceService;

    public AdminEvidenceController(AdminEvidenceService evidenceService) {
        this.evidenceService = evidenceService;
    }

    @GetMapping
    public List<AdminEvidenceResponse> getEvidence() {
        return evidenceService.getAllEvidence();
    }
}
