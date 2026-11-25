package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.DriverVehicleAssignmentRepository;
import com.smartfleet.smartfleetbackend.Repository.EvidenceRepository;
import com.smartfleet.smartfleetbackend.Repository.TripRepository;
import com.smartfleet.smartfleetbackend.entity.DriverVehicleAssignment;
import com.smartfleet.smartfleetbackend.entity.Trip;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class TripService {

    private final TripRepository tripRepository;
    private final EvidenceRepository evidenceRepository;
    private final DriverVehicleAssignmentRepository assignmentRepository;
    private final RoutingService routingService;
    private final RouteAnalysisService routeAnalysisService;
    private final GpsRecordService gpsRecordService;
    private final FuelAnomalyService fuelAnomalyService;

    public TripService(
            TripRepository tripRepository,
            EvidenceRepository evidenceRepository,
            DriverVehicleAssignmentRepository assignmentRepository,
            RoutingService routingService,
            RouteAnalysisService routeAnalysisService,
            GpsRecordService gpsRecordService,
            FuelAnomalyService fuelAnomalyService) {

        this.tripRepository = tripRepository;
        this.evidenceRepository = evidenceRepository;
        this.assignmentRepository = assignmentRepository;
        this.routingService = routingService;
        this.routeAnalysisService = routeAnalysisService;
        this.gpsRecordService = gpsRecordService;
        this.fuelAnomalyService = fuelAnomalyService;
    }

    // ---------------------------------------------------------
    // START TRIP
    // ---------------------------------------------------------

    @Transactional
    public Trip startTrip(
            Long assignmentId,
            String origin,
            Double originLatitude,
            Double originLongitude,
            String destination,
            Double destinationLatitude,
            Double destinationLongitude) {

        DriverVehicleAssignment assignment =
                assignmentRepository.findByIdForUpdate(assignmentId)
                        .orElseThrow(() ->
                                new RuntimeException(
                                        "Assignment not found"));

        // Assignment must be active
        if (!"ACTIVE".equalsIgnoreCase(assignment.getStatus())) {
            throw new RuntimeException(
                    "Assignment is not active");
        }

        // Assignment must belong to today
        if (assignment.getAssignedDate() == null || !assignment.getAssignedDate().equals(LocalDate.now())) {

            throw new RuntimeException(
                    "Assignment is not valid for today");
        }

        // Keep a trip with missing start evidence recoverable and prevent duplicates.
        List<Trip> existingTrips = tripRepository
                .findByAssignment_AssignmentIdAndStatusIn(
                        assignmentId,
                        List.of("ONGOING", "AWAITING_START_EVIDENCE", "AWAITING_END_EVIDENCE"));
        if (!existingTrips.isEmpty()) {
            Trip existing = existingTrips.get(0);
            if (existingTrips.size() == 1
                    && "AWAITING_START_EVIDENCE".equalsIgnoreCase(existing.getStatus())
                    && sameRoute(existing, origin, originLatitude, originLongitude,
                            destination, destinationLatitude, destinationLongitude)) {
                return existing;
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "ACTIVE_TRIP_EXISTS: An active trip already exists for this assignment. Recover it from the driver dashboard.");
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
        trip.setStatus("AWAITING_START_EVIDENCE");

        // Route information
        trip.setPlannedDistanceKm(
                route.distanceMeters() / 1000.0
        );

        trip.setRouteDistanceMeters(
                Math.round(route.distanceMeters())
        );

        trip.setRouteDurationSeconds(
                Math.round(route.durationSeconds())
        );

        trip.setRoutePolyline(
                route.encodedPolyline()
        );
        // Temporary demo mode skips segmentation, OSM, elevation, and terrain enrichment.
        trip.setRouteAnalysisJson(null);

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

    private boolean sameRoute(
            Trip trip, String origin, Double originLatitude, Double originLongitude,
            String destination, Double destinationLatitude, Double destinationLongitude) {
        return java.util.Objects.equals(trip.getOrigin(), origin)
                && java.util.Objects.equals(trip.getOriginLatitude(), originLatitude)
                && java.util.Objects.equals(trip.getOriginLongitude(), originLongitude)
                && java.util.Objects.equals(trip.getDestination(), destination)
                && java.util.Objects.equals(trip.getDestinationLatitude(), destinationLatitude)
                && java.util.Objects.equals(trip.getDestinationLongitude(), destinationLongitude);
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

    @Transactional
    public Trip completeTrip(Long tripId) {

        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() ->
                        new RuntimeException(
                                "Trip not found"));

        if ("COMPLETED".equalsIgnoreCase(trip.getStatus())) {
            closeAssignmentAfterTrip(trip);
            return trip;
        }

        if (!"AWAITING_END_EVIDENCE"
                .equalsIgnoreCase(trip.getStatus())) {

            throw new RuntimeException(
                    "Trip is not waiting for end evidence");
        }

        List<com.smartfleet.smartfleetbackend.entity.Evidence> evidence =
                evidenceRepository.findByTrip_TripId(tripId);
        boolean hasVerifiedStart = evidence.stream().anyMatch(item ->
                "START_DASHBOARD".equalsIgnoreCase(item.getEvidenceType())
                        && "VALID".equalsIgnoreCase(item.getStatus()));
        boolean hasVerifiedEnd = evidence.stream().anyMatch(item ->
                "END_DASHBOARD".equalsIgnoreCase(item.getEvidenceType())
                        && "VALID".equalsIgnoreCase(item.getStatus()));
        if (!hasVerifiedStart || !hasVerifiedEnd) {
            throw new RuntimeException(
                    "Verified start and end dashboard evidence are required before completing the trip");
        }

        trip.setStatus("COMPLETED");
        Trip completedTrip = tripRepository.save(trip);
        fuelAnomalyService.evaluateCompletedTrip(completedTrip);
        closeAssignmentAfterTrip(completedTrip);
        return completedTrip;
    }

    private void closeAssignmentAfterTrip(Trip trip) {
        DriverVehicleAssignment assignment = trip.getAssignment();
        if (assignment == null || !"ACTIVE".equalsIgnoreCase(assignment.getStatus())) {
            return;
        }

        List<Trip> otherInProgressTrips = tripRepository
                .findByAssignment_AssignmentIdAndStatusIn(
                        assignment.getAssignmentId(),
                        List.of(
                                "ONGOING",
                                "AWAITING_START_EVIDENCE",
                                "AWAITING_END_EVIDENCE"));
        boolean anotherTripIsInProgress = otherInProgressTrips.stream()
                .anyMatch(other -> !other.getTripId().equals(trip.getTripId()));
        if (anotherTripIsInProgress) {
            return;
        }

        assignment.setEndTime(
                trip.getEndTime() == null ? LocalDateTime.now() : trip.getEndTime());
        assignment.setStatus("COMPLETED");
        assignmentRepository.save(assignment);
    }

    // ---------------------------------------------------------
    // COORDINATE VALIDATION
    // ---------------------------------------------------------

    private void validateCoordinates(
            Double latitude,
            Double longitude) {

        if (latitude == null || longitude == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Latitude and longitude are required");
        }

        if (!Double.isFinite(latitude)
                || !Double.isFinite(longitude)
                || latitude < -90 || latitude > 90
                || longitude < -180 || longitude > 180) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid coordinates");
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




