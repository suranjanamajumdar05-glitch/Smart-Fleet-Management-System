package com.smartfleet.smartfleetbackend.Controller;

import com.smartfleet.smartfleetbackend.Service.DriverService;
import com.smartfleet.smartfleetbackend.dto.DriverCreateRequest;
import com.smartfleet.smartfleetbackend.dto.DriverAccountCreateRequest;
import com.smartfleet.smartfleetbackend.dto.DriverResponse;
import com.smartfleet.smartfleetbackend.dto.DriverUserOptionResponse;
import com.smartfleet.smartfleetbackend.entity.Driver;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/drivers")
public class DriverController {

    private final DriverService driverService;

    public DriverController(DriverService driverService) {
        this.driverService = driverService;
    }

    @GetMapping
    public List<DriverResponse> getAllDrivers() {
        return driverService.getAllDrivers();
    }

    @GetMapping("/available-users")
    public List<DriverUserOptionResponse> getAvailableDriverUsers() {
        return driverService.getAvailableDriverUsers();
    }

    @PostMapping
    public DriverResponse addDriver(
            @Valid @RequestBody DriverCreateRequest driver,
            @RequestParam Long userId) {

        return DriverResponse.from(driverService.addDriver(driver, userId));
    }

    @PostMapping("/with-account")
    public DriverResponse addDriverWithAccount(@Valid @RequestBody DriverAccountCreateRequest request) {
        return DriverResponse.from(driverService.addDriverWithAccount(request));
    }

    @PutMapping("/{id}")
    public DriverResponse updateDriver(
            @PathVariable Long id,
            @RequestBody Driver driver,
            @RequestParam Long userId) {

        return DriverResponse.from(driverService.updateDriver(id, driver, userId));
    }

    @DeleteMapping("/{id}")
    public void deleteDriver(@PathVariable Long id) {
        driverService.deleteDriver(id);
    }
}
