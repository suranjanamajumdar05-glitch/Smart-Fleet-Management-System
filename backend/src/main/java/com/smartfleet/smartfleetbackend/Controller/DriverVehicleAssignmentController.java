package com.smartfleet.smartfleetbackend.Controller;

import com.smartfleet.smartfleetbackend.Service.DriverVehicleAssignmentService;
import com.smartfleet.smartfleetbackend.entity.DriverVehicleAssignment;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;

@RestController
@RequestMapping("/api/assignments")
public class DriverVehicleAssignmentController {

    private final DriverVehicleAssignmentService assignmentService;

    public DriverVehicleAssignmentController(
            DriverVehicleAssignmentService assignmentService) {
        this.assignmentService = assignmentService;
    }

    @GetMapping
    public List<DriverVehicleAssignment> getAllAssignments() {
        return assignmentService.getAllAssignments();
    }

    @PostMapping
    public DriverVehicleAssignment createAssignment(
            @RequestParam Long driverId,
            @RequestParam Long vehicleId) {

        return assignmentService.createAssignment(driverId, vehicleId);
    }

    @PostMapping("/qr")
    @PreAuthorize("@driverAccess.canAccessDriver(#p0)")
    public DriverVehicleAssignment createAssignmentByQr(
            @RequestParam Long driverId,
            @RequestParam Long vehicleId,
            @RequestParam String qrIdentifier) {

        return assignmentService.createAssignmentByQr(
                driverId,
                vehicleId,
                qrIdentifier
        );
    }

    @GetMapping("/driver/{driverId}")
    @PreAuthorize("@driverAccess.canAccessDriver(#p0)")
    public List<DriverVehicleAssignment> getDriverAssignments(
            @PathVariable Long driverId) {

        return assignmentService.getDriverAssignments(driverId);
    }
}
