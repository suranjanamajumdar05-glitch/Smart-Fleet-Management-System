package com.smartfleet.smartfleetbackend.Controller;

import com.smartfleet.smartfleetbackend.Service.AdminTripHistoryService;
import com.smartfleet.smartfleetbackend.dto.TripHistoryResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/trips")
public class AdminTripHistoryController {
    private final AdminTripHistoryService tripHistoryService;

    public AdminTripHistoryController(AdminTripHistoryService tripHistoryService) {
        this.tripHistoryService = tripHistoryService;
    }

    @GetMapping("/history")
    public List<TripHistoryResponse> getTripHistory() {
        return tripHistoryService.getTripHistory();
    }
}
