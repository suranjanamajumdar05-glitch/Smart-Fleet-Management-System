package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.DriverRepository;
import com.smartfleet.smartfleetbackend.Repository.VehicleRepository;
import com.smartfleet.smartfleetbackend.dto.AdminDashboardResponse;
import org.springframework.stereotype.Service;

@Service
public class AdminDashboardService {
    private final VehicleRepository vehicleRepository;
    private final DriverRepository driverRepository;

    public AdminDashboardService(VehicleRepository vehicleRepository, DriverRepository driverRepository) {
        this.vehicleRepository = vehicleRepository;
        this.driverRepository = driverRepository;
    }

    public AdminDashboardResponse getDashboard() {
        AdminDashboardResponse response = new AdminDashboardResponse();
        response.setTotalVehicles(vehicleRepository.count());
        response.setActiveVehicles(vehicleRepository.countByStatusIgnoreCase("ACTIVE"));
        response.setInactiveVehicles(vehicleRepository.countByStatusIgnoreCase("INACTIVE"));
        response.setTotalDrivers(driverRepository.count());
        return response;
    }
}
