package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.DriverRepository;
import com.smartfleet.smartfleetbackend.Repository.UserRepository;
import com.smartfleet.smartfleetbackend.entity.Driver;
import com.smartfleet.smartfleetbackend.entity.User;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class DriverService {

    private final DriverRepository driverRepository;
    private final UserRepository userRepository;

    public DriverService(DriverRepository driverRepository,
                         UserRepository userRepository) {
        this.driverRepository = driverRepository;
        this.userRepository = userRepository;
    }

    public Driver addDriver(Driver driver, Long userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        driver.setUser(user);

        return driverRepository.save(driver);
    }

    public List<Driver> getAllDrivers() {
        return driverRepository.findAll();
    }

    public Driver updateDriver(Long id, Driver driver, Long userId) {

        Driver existingDriver = driverRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Driver not found"));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        existingDriver.setUser(user);
        existingDriver.setDriverCode(driver.getDriverCode());
        existingDriver.setFullName(driver.getFullName());
        existingDriver.setLicenseNumber(driver.getLicenseNumber());
        existingDriver.setLicenseExpiry(driver.getLicenseExpiry());
        existingDriver.setPhone(driver.getPhone());
        existingDriver.setAddress(driver.getAddress());
        existingDriver.setJoiningDate(driver.getJoiningDate());
        existingDriver.setStatus(driver.getStatus());

        return driverRepository.save(existingDriver);
    }

    public void deleteDriver(Long id) {
        driverRepository.deleteById(id);
    }
}