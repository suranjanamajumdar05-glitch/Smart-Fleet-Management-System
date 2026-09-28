package com.smartfleet.smartfleetbackend.Repository;

import com.smartfleet.smartfleetbackend.entity.Vehicle;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {
    boolean existsByVehicleCode(String vehicleCode);

    boolean existsByRegistrationNumber(String registrationNumber);

    boolean existsByVehicleCodeAndVehicleIdNot(String vehicleCode, Long vehicleId);

    boolean existsByRegistrationNumberAndVehicleIdNot(String registrationNumber, Long vehicleId);

    long countByStatusIgnoreCase(String status);
}
