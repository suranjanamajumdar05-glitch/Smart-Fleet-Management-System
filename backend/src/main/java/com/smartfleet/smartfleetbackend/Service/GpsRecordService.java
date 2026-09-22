package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.GpsRecordRepository;
import com.smartfleet.smartfleetbackend.Repository.TripRepository;
import com.smartfleet.smartfleetbackend.entity.GpsRecord;
import com.smartfleet.smartfleetbackend.entity.Trip;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Service
public class GpsRecordService {

    private static final double EARTH_RADIUS_KM = 6371.0;

    private final GpsRecordRepository gpsRecordRepository;
    private final TripRepository tripRepository;

    public GpsRecordService(
            GpsRecordRepository gpsRecordRepository,
            TripRepository tripRepository) {

        this.gpsRecordRepository = gpsRecordRepository;
        this.tripRepository = tripRepository;
    }

    // ---------------------------------------------------------
    // RECORD GPS POINT
    // ---------------------------------------------------------

    public GpsRecord recordGps(
            Long tripId,
            Double latitude,
            Double longitude,
            Double speedKmh) {

        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() ->
                        new RuntimeException("Trip not found"));

        if (!"ONGOING".equalsIgnoreCase(trip.getStatus())) {
            throw new RuntimeException(
                    "GPS can only be recorded for an ongoing trip");
        }

        validateCoordinates(latitude, longitude);

        GpsRecord gpsRecord = new GpsRecord();

        gpsRecord.setTrip(trip);
        gpsRecord.setVehicle(trip.getVehicle());
        gpsRecord.setLatitude(latitude);
        gpsRecord.setLongitude(longitude);
        gpsRecord.setSpeedKmh(speedKmh);
        gpsRecord.setRecordedAt(LocalDateTime.now());

        return gpsRecordRepository.save(gpsRecord);
    }

    // ---------------------------------------------------------
    // CALCULATE ACTUAL DISTANCE
    // ---------------------------------------------------------

    public double calculateActualDistance(Long tripId) {

        tripRepository.findById(tripId)
                .orElseThrow(() ->
                        new RuntimeException("Trip not found"));

        List<GpsRecord> gpsRecords =
                gpsRecordRepository
                        .findByTrip_TripId(tripId)
                        .stream()
                        .filter(record ->
                                record.getLatitude() != null &&
                                        record.getLongitude() != null &&
                                        record.getRecordedAt() != null
                        )
                        .sorted(
                                Comparator.comparing(
                                        GpsRecord::getRecordedAt
                                )
                        )
                        .toList();

        if (gpsRecords.size() < 2) {
            return 0.0;
        }

        double totalDistanceKm = 0.0;

        for (int i = 1; i < gpsRecords.size(); i++) {

            GpsRecord previous = gpsRecords.get(i - 1);
            GpsRecord current = gpsRecords.get(i);

            totalDistanceKm += calculateDistance(
                    previous.getLatitude(),
                    previous.getLongitude(),
                    current.getLatitude(),
                    current.getLongitude()
            );
        }

        return totalDistanceKm;
    }

    // ---------------------------------------------------------
    // CALCULATE + SAVE ACTUAL DISTANCE
    // ---------------------------------------------------------

    public double updateActualDistance(Long tripId) {

        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() ->
                        new RuntimeException("Trip not found"));

        double actualDistance =
                calculateActualDistance(tripId);

        trip.setActualDistanceKm(actualDistance);

        tripRepository.save(trip);

        return actualDistance;
    }

    // ---------------------------------------------------------
    // GET TRIP GPS RECORDS
    // ---------------------------------------------------------

    public List<GpsRecord> getTripGpsRecords(Long tripId) {

        return gpsRecordRepository
                .findByTrip_TripId(tripId)
                .stream()
                .sorted(
                        Comparator.comparing(
                                GpsRecord::getRecordedAt
                        )
                )
                .toList();
    }

    // ---------------------------------------------------------
    // GET VEHICLE GPS RECORDS
    // ---------------------------------------------------------

    public List<GpsRecord> getVehicleGpsRecords(Long vehicleId) {

        return gpsRecordRepository
                .findByVehicle_VehicleId(vehicleId)
                .stream()
                .sorted(
                        Comparator.comparing(
                                GpsRecord::getRecordedAt
                        )
                )
                .toList();
    }

    // ---------------------------------------------------------
    // HAVERSINE DISTANCE
    // ---------------------------------------------------------

    private double calculateDistance(
            double latitude1,
            double longitude1,
            double latitude2,
            double longitude2) {

        double latDifference =
                Math.toRadians(latitude2 - latitude1);

        double lonDifference =
                Math.toRadians(longitude2 - longitude1);

        double a =
                Math.sin(latDifference / 2)
                        * Math.sin(latDifference / 2)
                        +
                        Math.cos(Math.toRadians(latitude1))
                                * Math.cos(Math.toRadians(latitude2))
                                * Math.sin(lonDifference / 2)
                                * Math.sin(lonDifference / 2);

        double c =
                2 * Math.atan2(
                        Math.sqrt(a),
                        Math.sqrt(1 - a)
                );

        return EARTH_RADIUS_KM * c;
    }

    // ---------------------------------------------------------
    // VALIDATE GPS
    // ---------------------------------------------------------

    private void validateCoordinates(
            Double latitude,
            Double longitude) {

        if (latitude == null || longitude == null) {
            throw new RuntimeException(
                    "Latitude and longitude are required");
        }

        if (latitude < -90 || latitude > 90) {
            throw new RuntimeException(
                    "Invalid latitude");
        }

        if (longitude < -180 || longitude > 180) {
            throw new RuntimeException(
                    "Invalid longitude");
        }
    }
}