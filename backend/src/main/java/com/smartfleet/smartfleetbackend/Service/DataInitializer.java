package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.RoleRepository;
import com.smartfleet.smartfleetbackend.entity.Role;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner initializeRoles(RoleRepository roleRepository) {
        return args -> {

            createRoleIfMissing(roleRepository, "ADMIN");
            createRoleIfMissing(roleRepository, "MANAGER");
            createRoleIfMissing(roleRepository, "DRIVER");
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
}