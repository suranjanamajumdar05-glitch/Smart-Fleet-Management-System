package com.smartfleet.smartfleetbackend.Controller;

import com.smartfleet.smartfleetbackend.Service.EvidenceService;
import com.smartfleet.smartfleetbackend.entity.Evidence;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/evidence")
public class EvidenceController {

    private final EvidenceService evidenceService;

    public EvidenceController(EvidenceService evidenceService) {
        this.evidenceService = evidenceService;
    }

    @PostMapping("/upload")
    public Evidence uploadEvidence(
            @RequestParam Long tripId,
            @RequestParam String evidenceType,
            @RequestParam MultipartFile file,
            @RequestParam(required = false) Double latitude,
            @RequestParam(required = false) Double longitude,
            @RequestParam(required = false) String qrIdentifier) {

        return evidenceService.uploadEvidence(
                tripId,
                evidenceType,
                file,
                latitude,
                longitude,
                qrIdentifier
        );
    }

    @GetMapping("/trip/{tripId}")
    public List<Evidence> getTripEvidence(
            @PathVariable Long tripId) {

        return evidenceService.getTripEvidence(tripId);
    }
}