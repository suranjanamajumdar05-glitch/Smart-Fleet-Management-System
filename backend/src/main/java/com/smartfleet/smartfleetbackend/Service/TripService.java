package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.DriverVehicleAssignmentRepository;
import com.smartfleet.smartfleetbackend.Repository.TripRepository;
import com.smartfleet.smartfleetbackend.entity.DriverVehicleAssignment;
import com.smartfleet.smartfleetbackend.entity.Trip;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class TripService {

    private final TripRepository tripRepository;
    private final DriverVehicleAssignmentRepository assignmentRepository;
    private final RoutingService routingService;
    private final GpsRecordService gpsRecordService;
    public TripService(
            TripRepository tripRepository,
            DriverVehicleAssignmentRepository assignmentRepository,
            RoutingService routingService,
            GpsRecordService gpsRecordService) {

        this.tripRepository = tripRepository;
        this.assignmentRepository = assignmentRepository;
        this.routingService = routingService;
        this.gpsRecordService = gpsRecordService;
    }

    // ---------------------------------------------------------
    // START TRIP
    // ---------------------------------------------------------

    public Trip startTrip(
            Long assignmentId,
            String origin,
            Double originLatitude,
            Double originLongitude,
            String destination,
            Double destinationLatitude,
            Double destinationLongitude) {

        DriverVehicleAssignment assignment =
                assignmentRepository.findById(assignmentId)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Assignment not found"));

        // Assignment must be active
        if (!"ACTIVE".equalsIgnoreCase(assignment.getStatus())) {
            throw new RuntimeException(
                    "Assignment is not active");
        }

        // Assignment must belong to today
        if (!assignment.getAssignedDate()
                .equals(LocalDate.now())) {

            throw new RuntimeException(
                    "Assignment is not valid for today");
        }

        // Prevent another ongoing trip
        if (tripRepository
                .findByAssignment_AssignmentIdAndStatus(
                        assignmentId,
                        "ONGOING")
                .isPresent()) {

            throw new RuntimeException(
                    "An ongoing trip already exists for this assignment");
        }

        // Validate coordinates
        validateCoordinates(
                originLatitude,
                originLongitude);

        validateCoordinates(
                destinationLatitude,
                destinationLongitude);

        // Ask routing service for the actual route
        RoutingService.RouteResult route =
                routingService.calculateRoute(
                        originLatitude,
                        originLongitude,
                        destinationLatitude,
                        destinationLongitude
                );

        Trip trip = new Trip();

        // Get driver + vehicle from assignment
        trip.setAssignment(assignment);
        trip.setDriver(assignment.getDriver());
        trip.setVehicle(assignment.getVehicle());

        // Origin
        trip.setOrigin(origin);
        trip.setOriginLatitude(originLatitude);
        trip.setOriginLongitude(originLongitude);

        // Destination
        trip.setDestination(destination);
        trip.setDestinationLatitude(destinationLatitude);
        trip.setDestinationLongitude(destinationLongitude);

        // Trip state
        trip.setStartTime(LocalDateTime.now());
        trip.setEndTime(null);
        trip.setStatus("ONGOING");

        // Route information
        trip.setPlannedDistanceKm(
                route.distanceMeters() / 1000.0
        );

        trip.setRouteDistanceMeters(
                route.distanceMeters()
        );

        trip.setRouteDurationSeconds(
                route.durationSeconds()
        );

        trip.setRoutePolyline(
                route.encodedPolyline()
        );

        // Actual distance will be calculated later
        trip.setActualDistanceKm(null);

        trip.setCreatedAt(LocalDateTime.now());

        return tripRepository.save(trip);
    }

    // ---------------------------------------------------------
    // GET ALL TRIPS
    // ---------------------------------------------------------

    public List<Trip> getAllTrips() {
        return tripRepository.findAll();
    }

    // ---------------------------------------------------------
    // GET DRIVER TRIPS
    // ---------------------------------------------------------

    public List<Trip> getDriverTrips(Long driverId) {
        return tripRepository.findByDriver_DriverId(driverId);
    }

    // ---------------------------------------------------------
    // GET TRIP BY ID
    // ---------------------------------------------------------

    public Trip getTripById(Long tripId) {

        return tripRepository.findById(tripId)
                .orElseThrow(() ->
                        new RuntimeException(
                                "Trip not found"));
    }

    // ---------------------------------------------------------
    // DESTINATION CHECK
    // ---------------------------------------------------------

    public boolean isDestinationReached(
            Long tripId,
            Double currentLatitude,
            Double currentLongitude) {

        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() ->
                        new RuntimeException(
                                "Trip not found"));

        if (!"ONGOING".equalsIgnoreCase(trip.getStatus())) {
            throw new RuntimeException(
                    "Destination check is only available for an ongoing trip");
        }

        validateCoordinates(
                currentLatitude,
                currentLongitude);

        if (trip.getDestinationLatitude() == null ||
                trip.getDestinationLongitude() == null) {

            throw new RuntimeException(
                    "Trip destination coordinates are missing");
        }

        double distanceMeters =
                calculateDistanceInMeters(
                        currentLatitude,
                        currentLongitude,
                        trip.getDestinationLatitude(),
                        trip.getDestinationLongitude()
                );

        // Allowed destination radius = 200 metres
        return distanceMeters <= 200.0;
    }

    // ---------------------------------------------------------
    // END TRIP
    // ---------------------------------------------------------

    public Trip endTrip(
            Long tripId,
            Double currentLatitude,
            Double currentLongitude) {

        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() ->
                        new RuntimeException("Trip not found"));

        if (!"ONGOING".equalsIgnoreCase(trip.getStatus())) {
            throw new RuntimeException(
                    "Trip is not currently ongoing");
        }

        boolean destinationReached =
                isDestinationReached(
                        tripId,
                        currentLatitude,
                        currentLongitude
                );

        if (!destinationReached) {
            throw new RuntimeException(
                    "Destination has not been reached yet");
        }

        /*
         * GPS tracking should already have stored
         * the vehicle's GPS trail in gps_records.
         *
         * Now calculate the actual road distance
         * using the stored GPS trail.
         */
        double actualDistance =
                gpsRecordService.updateActualDistance(tripId);

        trip.setActualDistanceKm(actualDistance);

        trip.setEndTime(LocalDateTime.now());

        // End Trip succeeded, but end odometer
        // evidence is still pending.
        trip.setStatus("AWAITING_END_EVIDENCE");

        return tripRepository.save(trip);
    }

    // ---------------------------------------------------------
    // COMPLETE TRIP
    // ---------------------------------------------------------

    public Trip completeTrip(Long tripId) {

        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() ->
                        new RuntimeException(
                                "Trip not found"));

        if (!"AWAITING_END_EVIDENCE"
                .equalsIgnoreCase(trip.getStatus())) {

            throw new RuntimeException(
                    "Trip is not waiting for end evidence");
        }

        trip.setStatus("COMPLETED");

        return tripRepository.save(trip);
    }

    // ---------------------------------------------------------
    // COORDINATE VALIDATION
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

    // ---------------------------------------------------------
    // DISTANCE CALCULATION
    // ---------------------------------------------------------

    private double calculateDistanceInMeters(
            double latitude1,
            double longitude1,
            double latitude2,
            double longitude2) {

        final double earthRadiusMeters = 6371000.0;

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

        return earthRadiusMeters * c;
    }
}