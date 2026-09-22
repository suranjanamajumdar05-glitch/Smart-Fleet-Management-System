package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.EvidenceRepository;
import com.smartfleet.smartfleetbackend.Repository.TripRepository;
import com.smartfleet.smartfleetbackend.Repository.VehicleQrCodeRepository;
import com.smartfleet.smartfleetbackend.entity.Evidence;
import com.smartfleet.smartfleetbackend.entity.Trip;
import com.smartfleet.smartfleetbackend.entity.VehicleQrCode;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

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

    private final EvidenceRepository evidenceRepository;
    private final TripRepository tripRepository;
    private final VehicleQrCodeRepository vehicleQrCodeRepository;

    private final Path uploadDirectory =
            Paths.get("uploads/evidence");

    public EvidenceService(
            EvidenceRepository evidenceRepository,
            TripRepository tripRepository,
            VehicleQrCodeRepository vehicleQrCodeRepository) {

        this.evidenceRepository = evidenceRepository;
        this.tripRepository = tripRepository;
        this.vehicleQrCodeRepository = vehicleQrCodeRepository;
    }

    // ---------------------------------------------------------
    // UPLOAD EVIDENCE
    // ---------------------------------------------------------

    public Evidence uploadEvidence(
            Long tripId,
            String evidenceType,
            MultipartFile file,
            Double latitude,
            Double longitude,
            String qrIdentifier) {

        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() ->
                        new RuntimeException("Trip not found"));

        if (file == null || file.isEmpty()) {
            throw new RuntimeException("Evidence file is empty");
        }

        if (evidenceType == null || evidenceType.isBlank()) {
            throw new RuntimeException("Evidence type is required");
        }

        // -----------------------------------------------------
        // CHECK END EVIDENCE FLOW
        // -----------------------------------------------------

        if ("END_ODOMETER".equalsIgnoreCase(evidenceType)) {

            if (!"AWAITING_END_EVIDENCE"
                    .equalsIgnoreCase(trip.getStatus())) {

                throw new RuntimeException(
                        "End odometer evidence is only allowed after ending the trip");
            }
        }

        try {

            Files.createDirectories(uploadDirectory);

            String originalFileName =
                    file.getOriginalFilename();

            String extension = "";

            if (originalFileName != null &&
                    originalFileName.contains(".")) {

                extension = originalFileName.substring(
                        originalFileName.lastIndexOf("."));
            }

            String fileName =
                    UUID.randomUUID() + extension;

            Path targetPath =
                    uploadDirectory.resolve(fileName);

            Files.copy(
                    file.getInputStream(),
                    targetPath,
                    StandardCopyOption.REPLACE_EXISTING
            );

            String fileHash =
                    calculateFileHash(targetPath);

            boolean qrVerified = false;

            // -------------------------------------------------
            // START EVIDENCE QR VERIFICATION
            // -------------------------------------------------

            boolean startEvidence =
                    "START_ODOMETER".equalsIgnoreCase(evidenceType)
                            || "START_FUEL".equalsIgnoreCase(evidenceType);

            if (startEvidence) {

                if (qrIdentifier == null ||
                        qrIdentifier.isBlank()) {

                    throw new RuntimeException(
                            "QR verification is required for start evidence");
                }

                VehicleQrCode qrCode =
                        vehicleQrCodeRepository
                                .findByQrIdentifier(qrIdentifier)
                                .orElseThrow(() ->
                                        new RuntimeException(
                                                "QR code not found"));

                if (!qrCode.getVehicle()
                        .getVehicleId()
                        .equals(trip.getVehicle().getVehicleId())) {

                    throw new RuntimeException(
                            "QR does not match the trip vehicle");
                }

                qrVerified = true;
            }

            // -------------------------------------------------
            // CREATE EVIDENCE
            // -------------------------------------------------

            Evidence evidence = new Evidence();

            evidence.setTrip(trip);
            evidence.setVehicle(trip.getVehicle());
            evidence.setDriver(trip.getDriver());

            evidence.setEvidenceType(evidenceType);

            evidence.setFileUrl(
                    "/uploads/evidence/" + fileName);

            evidence.setFileHash(fileHash);

            evidence.setCapturedAt(LocalDateTime.now());

            evidence.setLatitude(latitude);
            evidence.setLongitude(longitude);

            evidence.setQrIdentifier(qrIdentifier);
            evidence.setQrVerified(qrVerified);

            // -------------------------------------------------
            // VALIDATION STATUS
            // -------------------------------------------------

            boolean validEvidence =
                    qrVerified
                            || "END_ODOMETER".equalsIgnoreCase(evidenceType)
                            || "END_FUEL".equalsIgnoreCase(evidenceType);

            evidence.setStatus(
                    validEvidence
                            ? "VALID"
                            : "FLAGGED"
            );

            Evidence savedEvidence =
                    evidenceRepository.save(evidence);

            // -------------------------------------------------
            // COMPLETE TRIP
            // -------------------------------------------------

            if ("END_ODOMETER".equalsIgnoreCase(evidenceType)
                    && "VALID".equalsIgnoreCase(
                    savedEvidence.getStatus())) {

                trip.setStatus("COMPLETED");

                tripRepository.save(trip);
            }

            return savedEvidence;

        } catch (IOException e) {

            throw new RuntimeException(
                    "Failed to save evidence file",
                    e
            );
        }
    }

    // ---------------------------------------------------------
    // GET TRIP EVIDENCE
    // ---------------------------------------------------------

    public List<Evidence> getTripEvidence(Long tripId) {

        return evidenceRepository
                .findByTrip_TripId(tripId);
    }

    // ---------------------------------------------------------
    // FILE HASH
    // ---------------------------------------------------------

    private String calculateFileHash(Path filePath) {

        try {

            byte[] fileBytes =
                    Files.readAllBytes(filePath);

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash =
                    digest.digest(fileBytes);

            StringBuilder hexString =
                    new StringBuilder();

            for (byte b : hash) {

                String hex =
                        Integer.toHexString(0xff & b);

                if (hex.length() == 1) {
                    hexString.append('0');
                }

                hexString.append(hex);
            }

            return hexString.toString();

        } catch (Exception e) {

            throw new RuntimeException(
                    "Failed to calculate file hash",
                    e
            );
        }
    }
}