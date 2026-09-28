package com.smartfleet.smartfleetbackend.Controller;

import com.smartfleet.smartfleetbackend.Service.DriverDashboardService;
import com.smartfleet.smartfleetbackend.dto.DriverDashboardDto;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;

@RestController
@RequestMapping("/api/driver/dashboard")
public class DriverDashboardController {

    private final DriverDashboardService dashboardService;

    public DriverDashboardController(
            DriverDashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/{driverId}")
    @PreAuthorize("@driverAccess.canAccessDriver(#p0)")
    public DriverDashboardDto getDashboard(
            @PathVariable Long driverId) {

        return dashboardService.getDashboard(driverId);
    }
}
