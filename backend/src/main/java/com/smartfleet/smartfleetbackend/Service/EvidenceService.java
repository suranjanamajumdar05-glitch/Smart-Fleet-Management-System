package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.EvidenceRepository;
import com.smartfleet.smartfleetbackend.Repository.DashboardReadingRepository;
import com.smartfleet.smartfleetbackend.Repository.TripRepository;
import com.smartfleet.smartfleetbackend.entity.DashboardReading;
import com.smartfleet.smartfleetbackend.entity.Evidence;
import com.smartfleet.smartfleetbackend.entity.Trip;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class EvidenceService {

    private static final Logger log = LoggerFactory.getLogger(EvidenceService.class);
    private static final double START_DEMO_ODOMETER_KM = 205343.0;
    private static final double START_DEMO_FUEL_PERCENTAGE = 35.0;
    private static final double END_DEMO_ODOMETER_KM = 205361.0;
    private static final double END_DEMO_FUEL_PERCENTAGE = 10.0;
    private static final double DEMO_EXPECTED_MILEAGE_KM_PER_LITER = 7.5;
    private final EvidenceRepository evidenceRepository;
    private final DashboardReadingRepository dashboardReadingRepository;
    private final TripRepository tripRepository;
    private final FuelAnomalyService fuelAnomalyService;
    private final Path uploadDirectory;

    public EvidenceService(
            EvidenceRepository evidenceRepository,
            DashboardReadingRepository dashboardReadingRepository,
            TripRepository tripRepository,
            FuelAnomalyService fuelAnomalyService,
            @Value("${evidence.storage.directory:uploads/evidence}") String uploadDirectory) {
        this.evidenceRepository = evidenceRepository;
        this.dashboardReadingRepository = dashboardReadingRepository;
        this.tripRepository = tripRepository;
        this.fuelAnomalyService = fuelAnomalyService;
        this.uploadDirectory = Paths.get(uploadDirectory).toAbsolutePath().normalize();
    }

    @Transactional
    public Evidence uploadEvidence(
            Long tripId,
            String evidenceType,
            MultipartFile file,
            Double latitude,
            Double longitude) {

        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> invalid(HttpStatus.NOT_FOUND, "TRIP_INVALID", "Trip not found."));
        if (file == null || file.isEmpty()) {
            throw invalid(HttpStatus.BAD_REQUEST, "INVALID_IMAGE", "Evidence image is empty.");
        }
        if (file.getSize() > 10L * 1024L * 1024L) {
            throw invalid(HttpStatus.PAYLOAD_TOO_LARGE, "IMAGE_TOO_LARGE", "Evidence image must be 10 MB or smaller.");
        }
        boolean start = "START_DASHBOARD".equalsIgnoreCase(evidenceType);
        boolean end = "END_DASHBOARD".equalsIgnoreCase(evidenceType);
        if (!start && !end) {
            throw invalid(HttpStatus.BAD_REQUEST, "EVIDENCE_TYPE_INVALID", "Evidence type must be START_DASHBOARD or END_DASHBOARD.");
        }
        String extension = validateAndGetImageExtension(file);

        if (trip.getAssignment() == null || trip.getDriver() == null || trip.getVehicle() == null
                || !trip.getDriver().getDriverId().equals(trip.getAssignment().getDriver().getDriverId())
                || !trip.getVehicle().getVehicleId().equals(trip.getAssignment().getVehicle().getVehicleId())) {
            throw invalid(HttpStatus.UNPROCESSABLE_ENTITY, "ASSIGNMENT_INVALID", "Trip driver and vehicle do not match its assignment.");
        }
        final byte[] imageBytes;
        try {
            imageBytes = file.getBytes();
        } catch (IOException exception) {
            throw invalid(HttpStatus.BAD_REQUEST, "INVALID_IMAGE", "Could not read the dashboard image.");
        }
        String fileHash = calculateFileHash(imageBytes);

        List<Evidence> existingForType = evidenceRepository.findByTrip_TripIdAndEvidenceType(tripId, start ? "START_DASHBOARD" : "END_DASHBOARD");
        Evidence acceptedEvidence = existingForType.stream()
                .filter(item -> "VALID".equalsIgnoreCase(item.getStatus()))
                .findFirst().orElse(null);
        if (acceptedEvidence != null) {
            if (fileHash.equals(acceptedEvidence.getFileHash())) {
                return acceptedEvidence;
            }
            throw invalid(HttpStatus.CONFLICT, "EVIDENCE_ALREADY_ACCEPTED", "Verified dashboard evidence already exists for this trip stage.");
        }
        if (start && !"AWAITING_START_EVIDENCE".equalsIgnoreCase(trip.getStatus())
                && !"ONGOING".equalsIgnoreCase(trip.getStatus())) {
            throw invalid(HttpStatus.CONFLICT, "TRIP_INVALID", "Start dashboard evidence is not expected for this trip.");
        }
        if (end && !"AWAITING_END_EVIDENCE".equalsIgnoreCase(trip.getStatus())) {
            throw invalid(HttpStatus.CONFLICT, "TRIP_INVALID", "End dashboard evidence is only allowed after the destination check.");
        }
        if (end && evidenceRepository.findByTrip_TripIdAndEvidenceType(tripId, "START_DASHBOARD").stream()
                .noneMatch(item -> "VALID".equalsIgnoreCase(item.getStatus()))) {
            throw invalid(HttpStatus.CONFLICT, "DASHBOARD_DATA_NOT_FOUND", "Accepted start dashboard evidence is required first.");
        }

        // Demo workflow values supplied for this project; the uploaded photo is
        // retained as evidence but is not sent to a computer-vision/OCR model.
        double odometerKm = start ? START_DEMO_ODOMETER_KM : END_DEMO_ODOMETER_KM;
        double fuelPercentage = start ? START_DEMO_FUEL_PERCENTAGE : END_DEMO_FUEL_PERCENTAGE;
        if (end) {
            fuelAnomalyService.validateEndDashboardReadings(trip, odometerKm, fuelPercentage);
        }

        String fileName = UUID.randomUUID() + extension;
        Path target = uploadDirectory.resolve(fileName).normalize();
        if (!target.startsWith(uploadDirectory)) {
            throw invalid(HttpStatus.INTERNAL_SERVER_ERROR, "EVIDENCE_SAVE_FAILED", "Could not store the dashboard evidence.");
        }
        boolean fileWritten = false;
        try {
            Files.createDirectories(uploadDirectory);
            Files.copy(new ByteArrayInputStream(imageBytes), target, StandardCopyOption.REPLACE_EXISTING);
            fileWritten = true;

            Evidence evidence = new Evidence();
            evidence.setTrip(trip);
            evidence.setVehicle(trip.getVehicle());
            evidence.setDriver(trip.getDriver());
            evidence.setEvidenceType(start ? "START_DASHBOARD" : "END_DASHBOARD");
            evidence.setOdometerKm(odometerKm);
            evidence.setFuelLevelPercent(fuelPercentage);
            evidence.setFileUrl("/api/evidence/files/" + fileName);
            evidence.setFileHash(fileHash);
            evidence.setCapturedAt(LocalDateTime.now());
            evidence.setLatitude(latitude);
            evidence.setLongitude(longitude);
            evidence.setUploadedAt(LocalDateTime.now());
            evidence.setStatus("VALID");
            Evidence saved = evidenceRepository.saveAndFlush(evidence);
            DashboardReading reading = new DashboardReading();
            reading.setEvidence(saved);
            reading.setOdometerKm(odometerKm);
            reading.setFuelLevelPercent(fuelPercentage);
            reading.setReadingSource("HARDCODED_DEMO");
            reading.setRecordedAt(LocalDateTime.now());
            if (end) {
                Evidence startEvidence = evidenceRepository
                        .findByTrip_TripIdAndEvidenceType(tripId, "START_DASHBOARD").stream()
                        .filter(item -> "VALID".equalsIgnoreCase(item.getStatus()))
                        .findFirst()
                        .orElseThrow(() -> invalid(HttpStatus.CONFLICT, "DASHBOARD_DATA_NOT_FOUND",
                                "Accepted start dashboard evidence is required first."));
                reading.setEstimatedFuelLiters(
                        (odometerKm - startEvidence.getOdometerKm()) / DEMO_EXPECTED_MILEAGE_KM_PER_LITER);
            }
            dashboardReadingRepository.saveAndFlush(reading);
            if (start && "AWAITING_START_EVIDENCE".equalsIgnoreCase(trip.getStatus())) {
                trip.setStatus("ONGOING");
                tripRepository.save(trip);
            }
            log.info("Accepted {} evidence saved tripId={} evidenceId={}", evidenceType, tripId, saved.getEvidenceId());
            return saved;
        } catch (IOException exception) {
            if (fileWritten) {
                try { Files.deleteIfExists(target); }
                catch (IOException cleanupException) { log.warn("Could not clean up rejected evidence file for tripId={}", tripId); }
            }
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "EVIDENCE_SAVE_FAILED: Could not store verified dashboard evidence.",
                    exception);
        } catch (RuntimeException exception) {
            if (fileWritten) {
                try { Files.deleteIfExists(target); }
                catch (IOException cleanupException) { log.warn("Could not clean up rejected evidence file for tripId={}", tripId); }
            }
            throw exception;
        }
    }

    public List<Evidence> getTripEvidence(Long tripId) {
        return evidenceRepository.findByTrip_TripId(tripId);
    }

    private String calculateFileHash(byte[] fileBytes) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(fileBytes);
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte value : hash) hex.append(String.format("%02x", value));
            return hex.toString();
        } catch (Exception exception) {
            throw new IllegalStateException("Could not hash dashboard evidence", exception);
        }
    }

    private String validateAndGetImageExtension(MultipartFile file) {
        String filename = file.getOriginalFilename();
        String filenameLower = filename == null ? "" : filename.toLowerCase(java.util.Locale.ROOT);
        if (filenameLower.endsWith(".jpg") || filenameLower.endsWith(".jpeg")) {
            return ".jpg";
        }
        if (filenameLower.endsWith(".png")) {
            return ".png";
        }
        if (filenameLower.endsWith(".webp")) {
            return ".webp";
        }
        throw invalid(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "INVALID_IMAGE",
                "Evidence filename must end with .jpg, .jpeg, .png, or .webp.");
    }

    private ResponseStatusException invalid(HttpStatus status, String code, String message) {
        return new ResponseStatusException(status, code + ": " + message);
    }
}
