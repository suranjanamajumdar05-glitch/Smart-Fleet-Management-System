package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.EvidenceRepository;
import com.smartfleet.smartfleetbackend.Repository.DashboardReadingRepository;
import com.smartfleet.smartfleetbackend.Repository.TripRepository;
import com.smartfleet.smartfleetbackend.entity.Driver;
import com.smartfleet.smartfleetbackend.entity.DriverVehicleAssignment;
import com.smartfleet.smartfleetbackend.entity.DashboardReading;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EvidenceServiceTest {
    @Mock private EvidenceRepository evidenceRepository;
    @Mock private DashboardReadingRepository dashboardReadingRepository;
    @Mock private TripRepository tripRepository;
    @Mock private FuelAnomalyService fuelAnomalyService;

    private Path tempDirectory;

    private EvidenceService service;
    private Trip trip;
    private MockMultipartFile dashboardImage;

    @BeforeEach
    void setUp() throws Exception {
        tempDirectory = Files.createTempDirectory(Path.of("target"), "evidence-test-");
        service = new EvidenceService(evidenceRepository, dashboardReadingRepository, tripRepository,
                fuelAnomalyService, tempDirectory.toString());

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
    void savesConfiguredDemoStartReadingsAndStartsPendingTrip() throws Exception {
        when(evidenceRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var saved = service.uploadEvidence(12L, "START_DASHBOARD", dashboardImage, null, null);

        assertEquals("VALID", saved.getStatus());
        assertEquals(null, saved.getQrIdentifier());
        assertEquals(null, saved.getQrVerified());
        assertEquals(205343.0, saved.getOdometerKm());
        assertEquals(35.0, saved.getFuelLevelPercent());
        assertEquals("ONGOING", trip.getStatus());
        org.mockito.ArgumentCaptor<DashboardReading> reading = org.mockito.ArgumentCaptor.forClass(DashboardReading.class);
        verify(dashboardReadingRepository).saveAndFlush(reading.capture());
        assertEquals(saved, reading.getValue().getEvidence());
        assertEquals(205343.0, reading.getValue().getOdometerKm());
        assertEquals(35.0, reading.getValue().getFuelLevelPercent());
        assertEquals("HARDCODED_DEMO", reading.getValue().getReadingSource());
        verify(tripRepository).save(trip);
        try (Stream<Path> files = Files.list(tempDirectory)) {
            assertEquals(1, files.count());
        }
    }

    @Test
    void sameAcceptedPhotoRetryReturnsExistingEvidenceWithoutCreatingDuplicates() throws Exception {
        when(evidenceRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        var accepted = service.uploadEvidence(12L, "START_DASHBOARD", dashboardImage, null, null);
        when(evidenceRepository.findByTrip_TripIdAndEvidenceType(12L, "START_DASHBOARD"))
                .thenReturn(List.of(accepted));

        var retry = service.uploadEvidence(12L, "START_DASHBOARD", dashboardImage, null, null);

        assertEquals(accepted, retry);
        verify(dashboardReadingRepository, org.mockito.Mockito.times(1)).saveAndFlush(any());
        verify(evidenceRepository, org.mockito.Mockito.times(1)).saveAndFlush(any());
    }

    @Test
    void acceptsEndReadingsWithoutDashboardQrAfterAcceptedStart() throws Exception {
        trip.setStatus("AWAITING_END_EVIDENCE");
        Evidence startEvidence = new Evidence();
        startEvidence.setStatus("VALID");
        startEvidence.setOdometerKm(205343.0);
        startEvidence.setFuelLevelPercent(35.0);
        when(evidenceRepository.findByTrip_TripIdAndEvidenceType(12L, "START_DASHBOARD"))
                .thenReturn(List.of(startEvidence));
        when(evidenceRepository.findByTrip_TripIdAndEvidenceType(12L, "END_DASHBOARD"))
                .thenReturn(List.of());
        when(evidenceRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var saved = service.uploadEvidence(12L, "END_DASHBOARD", dashboardImage, null, null);

        assertEquals("VALID", saved.getStatus());
        assertEquals(null, saved.getQrVerified());
        assertEquals("AWAITING_END_EVIDENCE", trip.getStatus());
        verify(fuelAnomalyService).validateEndDashboardReadings(trip, 205361.0, 10.0);
        assertEquals(205361.0, saved.getOdometerKm());
        assertEquals(10.0, saved.getFuelLevelPercent());
        org.mockito.ArgumentCaptor<DashboardReading> reading = org.mockito.ArgumentCaptor.forClass(DashboardReading.class);
        verify(dashboardReadingRepository).saveAndFlush(reading.capture());
        assertEquals(2.4, reading.getValue().getEstimatedFuelLiters(), 0.01);
        assertEquals("HARDCODED_DEMO", reading.getValue().getReadingSource());
    }
}
