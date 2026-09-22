package com.smartfleet.smartfleetbackend.Controller;

import com.smartfleet.smartfleetbackend.Service.TripService;
import com.smartfleet.smartfleetbackend.entity.Trip;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/trips")
public class TripController {

    private final TripService tripService;

    public TripController(TripService tripService) {
        this.tripService = tripService;
    }

    // ---------------------------------------------------------
    // START TRIP
    // ---------------------------------------------------------

    @PostMapping("/start")
    public Trip startTrip(
            @RequestParam Long assignmentId,
            @RequestParam String origin,
            @RequestParam Double originLatitude,
            @RequestParam Double originLongitude,
            @RequestParam String destination,
            @RequestParam Double destinationLatitude,
            @RequestParam Double destinationLongitude) {

        return tripService.startTrip(
                assignmentId,
                origin,
                originLatitude,
                originLongitude,
                destination,
                destinationLatitude,
                destinationLongitude
        );
    }

    // ---------------------------------------------------------
    // GET ALL TRIPS
    // ---------------------------------------------------------

    @GetMapping
    public List<Trip> getAllTrips() {
        return tripService.getAllTrips();
    }

    // ---------------------------------------------------------
    // GET TRIP BY ID
    // ---------------------------------------------------------

    @GetMapping("/{tripId}")
    public Trip getTripById(
            @PathVariable Long tripId) {

        return tripService.getTripById(tripId);
    }

    // ---------------------------------------------------------
    // GET DRIVER TRIPS
    // ---------------------------------------------------------

    @GetMapping("/driver/{driverId}")
    public List<Trip> getDriverTrips(
            @PathVariable Long driverId) {

        return tripService.getDriverTrips(driverId);
    }

    // ---------------------------------------------------------
    // DESTINATION CHECK
    // ---------------------------------------------------------

    @GetMapping("/{tripId}/destination-check")
    public boolean checkDestination(
            @PathVariable Long tripId,
            @RequestParam Double latitude,
            @RequestParam Double longitude) {

        return tripService.isDestinationReached(
                tripId,
                latitude,
                longitude
        );
    }

    // ---------------------------------------------------------
    // END TRIP
    // ---------------------------------------------------------

    @PostMapping("/{tripId}/end")
    public Trip endTrip(
            @PathVariable Long tripId,
            @RequestParam Double latitude,
            @RequestParam Double longitude) {

        return tripService.endTrip(
                tripId,
                latitude,
                longitude
        );
    }
}