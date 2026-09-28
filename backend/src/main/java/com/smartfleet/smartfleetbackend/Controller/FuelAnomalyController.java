package com.smartfleet.smartfleetbackend.Controller;

import com.smartfleet.smartfleetbackend.Service.FuelAnomalyService;
import com.smartfleet.smartfleetbackend.entity.FuelAnomaly;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

@RestController
@RequestMapping("/api/admin/fuel-anomalies")
@PreAuthorize("hasRole('ADMIN')")
public class FuelAnomalyController {
    private final FuelAnomalyService service;

    public FuelAnomalyController(FuelAnomalyService service) { this.service = service; }

    @GetMapping
    public List<FuelAnomaly> getAlerts() { return service.getAlerts(); }
}
