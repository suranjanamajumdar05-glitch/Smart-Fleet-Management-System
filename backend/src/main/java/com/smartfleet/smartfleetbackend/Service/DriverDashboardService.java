package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.DriverRepository;
import com.smartfleet.smartfleetbackend.Repository.DriverVehicleAssignmentRepository;
import com.smartfleet.smartfleetbackend.Repository.TripRepository;
import com.smartfleet.smartfleetbackend.dto.DriverDashboardDto;
import com.smartfleet.smartfleetbackend.dto.TripSummaryDto;
import com.smartfleet.smartfleetbackend.entity.Driver;
import com.smartfleet.smartfleetbackend.entity.DriverVehicleAssignment;
import com.smartfleet.smartfleetbackend.entity.Trip;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
public class DriverDashboardService {

    private final DriverRepository driverRepository;
    private final DriverVehicleAssignmentRepository assignmentRepository;
    private final TripRepository tripRepository;

    public DriverDashboardService(
            DriverRepository driverRepository,
            DriverVehicleAssignmentRepository assignmentRepository,
            TripRepository tripRepository) {

        this.driverRepository = driverRepository;
        this.assignmentRepository = assignmentRepository;
        this.tripRepository = tripRepository;
    }

    public DriverDashboardDto getDashboard(Long driverId) {

        Driver driver = driverRepository.findById(driverId)
                .orElseThrow(() ->
                        new RuntimeException("Driver not found"));

        DriverDashboardDto dashboard = new DriverDashboardDto();

        dashboard.setDriverId(driver.getDriverId());
        dashboard.setDriverCode(driver.getDriverCode());
        dashboard.setDriverName(driver.getFullName());
        dashboard.setDriverStatus(driver.getStatus());

        LocalDate today = LocalDate.now();

        DriverVehicleAssignment currentAssignment =
                assignmentRepository
                        .findByDriver_DriverIdAndAssignedDateAndStatus(
                                driverId,
                                today,
                                "ACTIVE"
                        )
                        .orElse(null);

        if (currentAssignment != null) {

            dashboard.setCurrentVehicleId(
                    currentAssignment.getVehicle().getVehicleId()
            );

            dashboard.setCurrentVehicleNumber(
                    currentAssignment.getVehicle().getRegistrationNumber()
            );

            tripRepository
                    .findByAssignment_AssignmentIdAndStatus(
                            currentAssignment.getAssignmentId(),
                            "ONGOING"
                    )
                    .ifPresent(trip ->
                            dashboard.setCurrentTrip(
                                    convertToSummary(trip)
                            )
                    );
        }

        List<TripSummaryDto> recentTrips =
                tripRepository
                        .findTop5ByDriver_DriverIdOrderByStartTimeDesc(
                                driverId
                        )
                        .stream()
                        .map(this::convertToSummary)
                        .toList();

        dashboard.setRecentTrips(recentTrips);

        return dashboard;
    }

    private TripSummaryDto convertToSummary(Trip trip) {

        TripSummaryDto dto = new TripSummaryDto();

        dto.setTripId(trip.getTripId());

        dto.setVehicleNumber(
                trip.getVehicle().getRegistrationNumber()
        );

        dto.setOrigin(trip.getOrigin());
        dto.setDestination(trip.getDestination());
        dto.setStatus(trip.getStatus());
        dto.setStartTime(trip.getStartTime());
        dto.setEndTime(trip.getEndTime());

        return dto;
    }
}