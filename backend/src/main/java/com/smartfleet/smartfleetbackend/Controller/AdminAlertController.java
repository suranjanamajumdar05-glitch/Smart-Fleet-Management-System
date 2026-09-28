package com.smartfleet.smartfleetbackend.Controller;

import com.smartfleet.smartfleetbackend.Service.AdminAlertService;
import com.smartfleet.smartfleetbackend.dto.AdminAlertResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/alerts")
@PreAuthorize("hasRole('ADMIN')")
public class AdminAlertController {
    private final AdminAlertService alertService;

    public AdminAlertController(AdminAlertService alertService) {
        this.alertService = alertService;
    }

    @GetMapping
    public List<AdminAlertResponse> getAlerts() {
        return alertService.getAlerts();
    }
}
