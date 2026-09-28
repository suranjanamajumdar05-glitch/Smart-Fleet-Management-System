package com.smartfleet.smartfleetbackend.Controller;

import com.smartfleet.smartfleetbackend.Service.GpsRecordService;
import com.smartfleet.smartfleetbackend.entity.GpsRecord;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;

@RestController
@RequestMapping("/api/gps")
public class GpsRecordController {

    private final GpsRecordService gpsRecordService;

    public GpsRecordController(
            GpsRecordService gpsRecordService) {

        this.gpsRecordService = gpsRecordService;
    }

    // ---------------------------------------------------------
    // RECORD GPS
    // ---------------------------------------------------------

    @PostMapping
    @PreAuthorize("@driverAccess.canAccessTrip(#p0)")
    public GpsRecord recordGps(
            @RequestParam Long tripId,
            @RequestParam Double latitude,
            @RequestParam Double longitude,
            @RequestParam(required = false) Double speedKmh) {

        return gpsRecordService.recordGps(
                tripId,
                latitude,
                longitude,
                speedKmh
        );
    }

    // ---------------------------------------------------------
    // GET TRIP GPS RECORDS
    // ---------------------------------------------------------

    @GetMapping("/trip/{tripId}")
    public List<GpsRecord> getTripGpsRecords(
            @PathVariable Long tripId) {

        return gpsRecordService.getTripGpsRecords(tripId);
    }

    // ---------------------------------------------------------
    // GET VEHICLE GPS RECORDS
    // ---------------------------------------------------------

    @GetMapping("/vehicle/{vehicleId}")
    public List<GpsRecord> getVehicleGpsRecords(
            @PathVariable Long vehicleId) {

        return gpsRecordService.getVehicleGpsRecords(vehicleId);
    }

    // ---------------------------------------------------------
    // CALCULATE ACTUAL DISTANCE
    // ---------------------------------------------------------

    @GetMapping("/{tripId}/actual-distance")
    public double calculateActualDistance(
            @PathVariable Long tripId) {

        return gpsRecordService.calculateActualDistance(tripId);
    }

    // ---------------------------------------------------------
    // CALCULATE + SAVE ACTUAL DISTANCE
    // ---------------------------------------------------------

    @PutMapping("/{tripId}/actual-distance")
    public double updateActualDistance(
            @PathVariable Long tripId) {

        return gpsRecordService.updateActualDistance(tripId);
    }
}
