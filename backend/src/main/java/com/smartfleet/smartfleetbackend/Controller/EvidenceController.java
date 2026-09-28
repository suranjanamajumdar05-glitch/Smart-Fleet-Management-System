package com.smartfleet.smartfleetbackend.Controller;

import com.smartfleet.smartfleetbackend.Service.EvidenceService;
import com.smartfleet.smartfleetbackend.entity.Evidence;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.core.io.FileSystemResource;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import java.util.List;

@RestController
@RequestMapping("/api/evidence")
public class EvidenceController {

    private final EvidenceService evidenceService;
    @Value("${evidence.storage.directory:uploads/evidence}")
    private String evidenceStorageDirectory;

    public EvidenceController(EvidenceService evidenceService) {
        this.evidenceService = evidenceService;
    }

    @PostMapping("/upload")
    @PreAuthorize("@driverAccess.canAccessTrip(#p0)")
    public Evidence uploadEvidence(
            @RequestParam Long tripId,
            @RequestParam String evidenceType,
            @RequestParam MultipartFile file,
            @RequestParam(required = false) Double latitude,
            @RequestParam(required = false) Double longitude) {

        return evidenceService.uploadEvidence(
                tripId,
                evidenceType,
                file,
                latitude,
                longitude
        );
    }

    @GetMapping("/trip/{tripId}")
    @PreAuthorize("@driverAccess.canAccessTrip(#p0)")
    public List<Evidence> getTripEvidence(
            @PathVariable Long tripId) {

        return evidenceService.getTripEvidence(tripId);
    }

    @GetMapping("/files/{filename}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<FileSystemResource> getEvidenceFile(@PathVariable String filename) {
        if (!filename.matches("[0-9a-fA-F-]{36}\\.(jpg|png|webp)")) {
            return ResponseEntity.badRequest().build();
        }
        Path root = Paths.get(evidenceStorageDirectory).toAbsolutePath().normalize();
        Path file = root.resolve(filename).normalize();
        if (!file.startsWith(root) || !Files.isRegularFile(file)) {
            return ResponseEntity.notFound().build();
        }
        MediaType mediaType = filename.endsWith(".png") ? MediaType.IMAGE_PNG
                : filename.endsWith(".webp") ? MediaType.parseMediaType("image/webp")
                : MediaType.IMAGE_JPEG;
        return ResponseEntity.ok().contentType(mediaType)
                .body(new FileSystemResource(file));
    }
}
