package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.RoleRepository;
import com.smartfleet.smartfleetbackend.Repository.UserRepository;
import com.smartfleet.smartfleetbackend.entity.Role;
import com.smartfleet.smartfleetbackend.entity.User;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner initializeRoles(
            RoleRepository roleRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${smartfleet.bootstrap-admin.username:}") String adminUsername,
            @Value("${smartfleet.bootstrap-admin.password:}") String adminPassword) {
        return args -> {

            createRoleIfMissing(roleRepository, "ADMIN");
            createRoleIfMissing(roleRepository, "MANAGER");
            createRoleIfMissing(roleRepository, "DRIVER");
            bootstrapAdmin(roleRepository, userRepository, passwordEncoder, adminUsername, adminPassword);
        };
    }

    private void createRoleIfMissing(RoleRepository roleRepository, String roleName) {

        if (roleRepository.findByRoleName(roleName).isEmpty()) {

            Role role = new Role();
            role.setRoleName(roleName);

            roleRepository.save(role);

            System.out.println("Created role: " + roleName);
        }
    }

    private void bootstrapAdmin(RoleRepository roleRepository, UserRepository userRepository,
                                PasswordEncoder passwordEncoder, String username, String password) {
        if ((username == null || username.isBlank()) && (password == null || password.isBlank())) {
            return;
        }
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new IllegalStateException("Set both SMART_FLEET_BOOTSTRAP_ADMIN_USERNAME and SMART_FLEET_BOOTSTRAP_ADMIN_PASSWORD, or neither.");
        }
        String normalizedUsername = username.trim();
        if (normalizedUsername.length() < 3 || normalizedUsername.length() > 100) {
            throw new IllegalStateException("Bootstrap admin username must be between 3 and 100 characters.");
        }
        if (password.length() < 12 || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("Bootstrap admin password must be at least 12 characters and no more than 72 UTF-8 bytes.");
        }

        var existing = userRepository.findByUsername(normalizedUsername);
        if (existing.isPresent()) {
            User user = existing.get();
            if (user.getRole() == null || !"ADMIN".equalsIgnoreCase(user.getRole().getRoleName())) {
                throw new IllegalStateException("Bootstrap admin username is already assigned to a non-ADMIN account. Choose a different username.");
            }
            user.setPasswordHash(passwordEncoder.encode(password));
            user.setIsActive(true);
            userRepository.save(user);
            System.out.println("Bootstrap ADMIN credentials configured; password was stored as a BCrypt hash.");
            return;
        }

        Role adminRole = roleRepository.findByRoleName("ADMIN")
                .orElseThrow(() -> new IllegalStateException("ADMIN role was not initialized."));
        User admin = new User();
        admin.setUsername(normalizedUsername);
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setRole(adminRole);
        admin.setIsActive(true);
        admin.setCreatedAt(LocalDateTime.now());
        userRepository.save(admin);
        System.out.println("Bootstrap ADMIN account created; password was stored as a BCrypt hash.");
    }
}
