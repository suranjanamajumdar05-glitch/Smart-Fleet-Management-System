package com.smartfleet.smartfleetbackend.Repository;

import com.smartfleet.smartfleetbackend.entity.Driver;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DriverRepository extends JpaRepository<Driver, Long> {
    Optional<Driver> findByUser_UserId(Long userId);
    boolean existsByUser_UserId(Long userId);
    boolean existsByDriverCodeIgnoreCase(String driverCode);
}
