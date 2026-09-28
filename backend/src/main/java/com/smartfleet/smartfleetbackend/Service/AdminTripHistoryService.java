package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.TripRepository;
import com.smartfleet.smartfleetbackend.dto.TripHistoryResponse;
import com.smartfleet.smartfleetbackend.entity.Trip;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;

@Service
public class AdminTripHistoryService {
    private final TripRepository tripRepository;

    public AdminTripHistoryService(TripRepository tripRepository) {
        this.tripRepository = tripRepository;
    }

    public List<TripHistoryResponse> getTripHistory() {
        return tripRepository.findAll().stream()
                .sorted(Comparator.comparing(
                        Trip::getStartTime,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .map(trip -> new TripHistoryResponse(
                        trip.getTripId(),
                        trip.getStatus(),
                        trip.getStartTime(),
                        trip.getEndTime(),
                        trip.getOrigin(),
                        trip.getDestination(),
                        trip.getAssignment().getAssignmentId(),
                        trip.getDriver().getDriverId(),
                        trip.getDriver().getDriverCode(),
                        trip.getDriver().getFullName(),
                        trip.getVehicle().getVehicleId(),
                        trip.getVehicle().getVehicleCode(),
                        trip.getVehicle().getRegistrationNumber()))
                .toList();
    }
}
