package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.DriverRepository;
import com.smartfleet.smartfleetbackend.Repository.RoleRepository;
import com.smartfleet.smartfleetbackend.Repository.UserRepository;
import com.smartfleet.smartfleetbackend.dto.DriverAccountCreateRequest;
import com.smartfleet.smartfleetbackend.dto.DriverCreateRequest;
import com.smartfleet.smartfleetbackend.dto.DriverResponse;
import com.smartfleet.smartfleetbackend.dto.DriverUserOptionResponse;
import com.smartfleet.smartfleetbackend.entity.Driver;
import com.smartfleet.smartfleetbackend.entity.User;
import com.smartfleet.smartfleetbackend.entity.Role;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class DriverService {

    private final DriverRepository driverRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public DriverService(DriverRepository driverRepository,
                         UserRepository userRepository,
                         RoleRepository roleRepository,
                         PasswordEncoder passwordEncoder) {
        this.driverRepository = driverRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public Driver addDriverWithAccount(DriverAccountCreateRequest request) {
        String username = request.username().trim();
        if (userRepository.findByUsername(username).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username is already in use");
        }
        if (request.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must be no more than 72 UTF-8 bytes");
        }
        Role driverRole = roleRepository.findByRoleName("DRIVER")
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "DRIVER role is not configured"));

        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(driverRole);
        user.setIsActive(true);
        user.setCreatedAt(java.time.LocalDateTime.now());
        user = userRepository.save(user);

        return addDriver(request.driver(), user.getUserId());
    }

    public Driver addDriver(DriverCreateRequest request, Long userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User account not found"));

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select an active driver account");
        }
        if (user.getRole() == null || !"DRIVER".equalsIgnoreCase(user.getRole().getRoleName())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select an account with the DRIVER role");
        }
        if (driverRepository.existsByUser_UserId(userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This account is already linked to a driver");
        }
        if (driverRepository.existsByDriverCodeIgnoreCase(request.driverCode().trim())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Driver code is already in use");
        }

        Driver driver = new Driver();
        driver.setUser(user);
        driver.setDriverCode(request.driverCode().trim());
        driver.setFullName(request.fullName().trim());
        driver.setLicenseNumber(blankToNull(request.licenseNumber()));
        driver.setLicenseExpiry(request.licenseExpiry());
        driver.setPhone(blankToNull(request.phone()));
        driver.setAddress(blankToNull(request.address()));
        driver.setJoiningDate(request.joiningDate() == null ? LocalDate.now() : request.joiningDate());
        driver.setStatus(request.status() == null || request.status().isBlank() ? "ACTIVE" : request.status().trim());

        return driverRepository.save(driver);
    }

    public List<DriverResponse> getAllDrivers() {
        return driverRepository.findAll().stream().map(DriverResponse::from).toList();
    }

    public List<DriverUserOptionResponse> getAvailableDriverUsers() {
        Set<Long> linkedUserIds = driverRepository.findAll().stream()
                .map(driver -> driver.getUser().getUserId())
                .collect(Collectors.toCollection(HashSet::new));

        return userRepository.findAll().stream()
                .filter(user -> Boolean.TRUE.equals(user.getIsActive()))
                .filter(user -> user.getRole() != null && "DRIVER".equalsIgnoreCase(user.getRole().getRoleName()))
                .filter(user -> !linkedUserIds.contains(user.getUserId()))
                .map(user -> new DriverUserOptionResponse(user.getUserId(), user.getUsername()))
                .sorted(Comparator.comparing(DriverUserOptionResponse::username, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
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
