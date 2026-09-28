package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.EvidenceRepository;
import com.smartfleet.smartfleetbackend.Repository.TripRepository;
import com.smartfleet.smartfleetbackend.dto.DashboardAnalysisResponse;
import com.smartfleet.smartfleetbackend.entity.Driver;
import com.smartfleet.smartfleetbackend.entity.DriverVehicleAssignment;
import com.smartfleet.smartfleetbackend.entity.Evidence;
import com.smartfleet.smartfleetbackend.entity.Trip;
import com.smartfleet.smartfleetbackend.entity.Vehicle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EvidenceServiceTest {
    @Mock private EvidenceRepository evidenceRepository;
    @Mock private TripRepository tripRepository;
    @Mock private OcrAnalysisService ocrAnalysisService;
    @Mock private OcrResultService ocrResultService;
    @Mock private FuelAnomalyService fuelAnomalyService;

    private Path tempDirectory;

    private EvidenceService service;
    private Trip trip;
    private MockMultipartFile dashboardImage;

    @BeforeEach
    void setUp() throws Exception {
        tempDirectory = Files.createTempDirectory(Path.of("target"), "evidence-test-");
        service = new EvidenceService(evidenceRepository, tripRepository,
                ocrResultService, fuelAnomalyService, tempDirectory.toString());

        Driver driver = new Driver();
        ReflectionTestUtils.setField(driver, "driverId", 3L);
        Vehicle vehicle = new Vehicle();
        ReflectionTestUtils.setField(vehicle, "vehicleId", 8L);
        DriverVehicleAssignment assignment = new DriverVehicleAssignment();
        assignment.setDriver(driver);
        assignment.setVehicle(vehicle);
        trip = new Trip();
        ReflectionTestUtils.setField(trip, "tripId", 12L);
        trip.setDriver(driver);
        trip.setVehicle(vehicle);
        trip.setAssignment(assignment);
        trip.setStatus("AWAITING_START_EVIDENCE");

        dashboardImage = new MockMultipartFile("file", "dashboard.png", "image/png",
                new byte[]{(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0, 0, 0, 0});

        when(tripRepository.findById(12L)).thenReturn(Optional.of(trip));
        when(evidenceRepository.findByTrip_TripIdAndEvidenceType(12L, "START_DASHBOARD"))
                .thenReturn(List.of());
    }

    @AfterEach
    void cleanUp() throws Exception {
        try (var paths = Files.walk(tempDirectory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    @Test
    void acceptsDemoStartReadingsWithoutCallingOcrAndStartsPendingTrip() throws Exception {
        org.mockito.Mockito.lenient()
                .when(ocrAnalysisService.analyze(any(), eq("dashboard.png"), eq("START_DASHBOARD")))
                .thenReturn(new DashboardAnalysisResponse(true, 205000.0, 74.0));
        when(evidenceRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var saved = service.uploadEvidence(12L, "START_DASHBOARD", dashboardImage, null, null);

        assertEquals("VALID", saved.getStatus());
        assertEquals(null, saved.getQrIdentifier());
        assertEquals(null, saved.getQrVerified());
        assertEquals("ONGOING", trip.getStatus());
        verify(ocrResultService).saveDashboardReadings(saved, 205343.0, 35.0, "TEMPORARY_DEMO_VALUES");
        verify(ocrAnalysisService, org.mockito.Mockito.never()).analyze(any(), any(), any());
        verify(tripRepository).save(trip);
        try (Stream<Path> files = Files.list(tempDirectory)) {
            assertEquals(1, files.count());
        }
    }

    @Test
    void acceptsDemoReadingsWhenOcrFixtureHasNoOdometer() throws Exception {
        org.mockito.Mockito.lenient()
                .when(ocrAnalysisService.analyze(any(), eq("dashboard.png"), eq("START_DASHBOARD")))
                .thenReturn(new DashboardAnalysisResponse(true, null, 74.0));
        when(evidenceRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var saved = service.uploadEvidence(12L, "START_DASHBOARD", dashboardImage, null, null);

        assertEquals("VALID", saved.getStatus());
        assertEquals("ONGOING", trip.getStatus());
        verify(ocrResultService).saveDashboardReadings(saved, 205343.0, 35.0, "TEMPORARY_DEMO_VALUES");
        verify(ocrAnalysisService, org.mockito.Mockito.never()).analyze(any(), any(), any());
    }

    @Test
    void acceptsDemoReadingsWhenOcrFixtureHasNoFuel() throws Exception {
        org.mockito.Mockito.lenient()
                .when(ocrAnalysisService.analyze(any(), eq("dashboard.png"), eq("START_DASHBOARD")))
                .thenReturn(new DashboardAnalysisResponse(true, 205000.0, null));
        when(evidenceRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var saved = service.uploadEvidence(12L, "START_DASHBOARD", dashboardImage, null, null);

        assertEquals("VALID", saved.getStatus());
        assertEquals("ONGOING", trip.getStatus());
        verify(ocrResultService).saveDashboardReadings(saved, 205343.0, 35.0, "TEMPORARY_DEMO_VALUES");
        verify(ocrAnalysisService, org.mockito.Mockito.never()).analyze(any(), any(), any());
    }

    @Test
    void sameAcceptedPhotoRetryReturnsExistingEvidenceWithoutCreatingDuplicates() throws Exception {
        when(evidenceRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        var accepted = service.uploadEvidence(12L, "START_DASHBOARD", dashboardImage, null, null);
        when(evidenceRepository.findByTrip_TripIdAndEvidenceType(12L, "START_DASHBOARD"))
                .thenReturn(List.of(accepted));

        var retry = service.uploadEvidence(12L, "START_DASHBOARD", dashboardImage, null, null);

        assertEquals(accepted, retry);
        verify(ocrAnalysisService, org.mockito.Mockito.never()).analyze(any(), any(), any());
        verify(ocrResultService, org.mockito.Mockito.times(1))
                .saveDashboardReadings(accepted, 205343.0, 35.0, "TEMPORARY_DEMO_VALUES");
        verify(evidenceRepository, org.mockito.Mockito.times(1)).saveAndFlush(any());
    }

    @Test
    void acceptsEndReadingsWithoutDashboardQrAfterAcceptedStart() throws Exception {
        trip.setStatus("AWAITING_END_EVIDENCE");
        Evidence startEvidence = new Evidence();
        startEvidence.setStatus("VALID");
        when(evidenceRepository.findByTrip_TripIdAndEvidenceType(12L, "START_DASHBOARD"))
                .thenReturn(List.of(startEvidence));
        when(evidenceRepository.findByTrip_TripIdAndEvidenceType(12L, "END_DASHBOARD"))
                .thenReturn(List.of());
        org.mockito.Mockito.lenient()
                .when(ocrAnalysisService.analyze(any(), eq("dashboard.png"), eq("END_DASHBOARD")))
                .thenReturn(new DashboardAnalysisResponse(true, 205100.0, 60.0));
        when(evidenceRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var saved = service.uploadEvidence(12L, "END_DASHBOARD", dashboardImage, null, null);

        assertEquals("VALID", saved.getStatus());
        assertEquals(null, saved.getQrVerified());
        assertEquals("AWAITING_END_EVIDENCE", trip.getStatus());
        verify(fuelAnomalyService).validateEndDashboardReadings(trip, 205361.0, 0.0);
        verify(ocrResultService).saveDashboardReadings(saved, 205361.0, 0.0, "TEMPORARY_DEMO_VALUES");
        verify(ocrAnalysisService, org.mockito.Mockito.never()).analyze(any(), any(), any());
    }
}
