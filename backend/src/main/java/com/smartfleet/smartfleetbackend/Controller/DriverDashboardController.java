package com.smartfleet.smartfleetbackend.Controller;

import com.smartfleet.smartfleetbackend.Service.DriverDashboardService;
import com.smartfleet.smartfleetbackend.dto.DriverDashboardDto;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/driver/dashboard")
public class DriverDashboardController {

    private final DriverDashboardService dashboardService;

    public DriverDashboardController(
            DriverDashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/{driverId}")
    public DriverDashboardDto getDashboard(
            @PathVariable Long driverId) {

        return dashboardService.getDashboard(driverId);
    }
}