package com.smartfleet.smartfleetbackend.Repository;

import com.smartfleet.smartfleetbackend.entity.VehicleQrCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface VehicleQrCodeRepository extends JpaRepository<VehicleQrCode, Long> {

    Optional<VehicleQrCode> findByQrIdentifier(String qrIdentifier);

    Optional<VehicleQrCode> findByVehicle_VehicleId(Long vehicleId);

    boolean existsByQrIdentifier(String qrIdentifier);

    boolean existsByQrIdentifierAndQrIdNot(String qrIdentifier, Long qrId);
}
