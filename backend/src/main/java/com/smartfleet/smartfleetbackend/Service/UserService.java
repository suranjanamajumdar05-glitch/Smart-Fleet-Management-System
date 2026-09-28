package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.DriverRepository;
import com.smartfleet.smartfleetbackend.Repository.RoleRepository;
import com.smartfleet.smartfleetbackend.Repository.UserRepository;
import com.smartfleet.smartfleetbackend.dto.LoginRequest;
import com.smartfleet.smartfleetbackend.dto.LoginResponse;
import com.smartfleet.smartfleetbackend.entity.Driver;
import com.smartfleet.smartfleetbackend.entity.Role;
import com.smartfleet.smartfleetbackend.entity.User;
import org.springframework.stereotype.Service;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final DriverRepository driverRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;

    public UserService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            DriverRepository driverRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenService jwtTokenService
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.driverRepository = driverRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
    }

    public User addUser(User user, String roleName) {

        Role role = roleRepository.findByRoleName(roleName)
                .orElseThrow(() -> new RuntimeException("Role not found"));

        user.setRole(role);
        if (user.getPasswordHash() == null || user.getPasswordHash().isBlank()) {
            throw new RuntimeException("Password is required");
        }
        user.setPasswordHash(passwordEncoder.encode(user.getPasswordHash()));
        user.setIsActive(true);
        user.setCreatedAt(LocalDateTime.now());

        return userRepository.save(user);
    }

    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    public LoginResponse login(LoginRequest request) {

        String username = request.getUsername() == null
                ? ""
                : request.getUsername().trim();

        String password = request.getPassword() == null
                ? ""
                : request.getPassword().trim();

        if (username.isEmpty() || password.isEmpty()) {
            throw new RuntimeException("Username and password are required");
        }

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("Invalid username or password"));

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new RuntimeException("User account is inactive");
        }

        String storedPassword = user.getPasswordHash();
        boolean encodedPassword = storedPassword != null
                && storedPassword.startsWith("$2");

        if (encodedPassword) {
            if (!passwordEncoder.matches(password, storedPassword)) {
                throw new RuntimeException("Invalid username or password");
            }
        } else if (storedPassword == null || !storedPassword.equals(password)) {
            throw new RuntimeException("Invalid username or password");
        } else {
            // Existing demo accounts used plain text. Upgrade each account
            // to BCrypt after its owner successfully logs in once.
            user.setPasswordHash(passwordEncoder.encode(password));
            userRepository.save(user);
        }
        String roleName = user.getRole().getRoleName();

        Long driverId = null;
        String driverCode = null;
        String fullName = null;

        /*
         * A DRIVER user is connected to a Driver record.
         * Admin/Manager users don't need driver information.
         */
        if ("DRIVER".equalsIgnoreCase(roleName)) {

            Driver driver = driverRepository.findByUser_UserId(user.getUserId())
                    .orElseThrow(() -> new RuntimeException(
                            "Driver profile not found for this user"
                    ));

            driverId = driver.getDriverId();
            driverCode = driver.getDriverCode();
            fullName = driver.getFullName();
        }

        LoginResponse response = new LoginResponse(
                true,
                "Login successful",
                user.getUserId(),
                user.getUsername(),
                roleName,
                driverId,
                driverCode,
                fullName
        );
        response.setAccessToken(jwtTokenService.issueToken(user, roleName, driverId));
        response.setTokenType("Bearer");
        response.setExpiresInSeconds(JwtTokenService.TOKEN_LIFETIME_SECONDS);
        return response;
    }
}
