package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.VehicleQrCodeRepository;
import com.smartfleet.smartfleetbackend.Repository.VehicleRepository;
import com.smartfleet.smartfleetbackend.entity.Vehicle;
import com.smartfleet.smartfleetbackend.entity.VehicleQrCode;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class VehicleQrCodeService {

    private final VehicleQrCodeRepository vehicleQrCodeRepository;
    private final VehicleRepository vehicleRepository;

    public VehicleQrCodeService(VehicleQrCodeRepository vehicleQrCodeRepository,
                                VehicleRepository vehicleRepository) {
        this.vehicleQrCodeRepository = vehicleQrCodeRepository;
        this.vehicleRepository = vehicleRepository;
    }

    public VehicleQrCode addQrCode(Long vehicleId, String qrIdentifier) {

        Vehicle vehicle = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new RuntimeException("Vehicle not found"));

        if (vehicleQrCodeRepository.findByVehicle_VehicleId(vehicleId).isPresent()) {
            throw new RuntimeException("This vehicle already has a QR code");
        }

        if (vehicleQrCodeRepository.findByQrIdentifier(qrIdentifier).isPresent()) {
            throw new RuntimeException("QR identifier already exists");
        }

        VehicleQrCode qrCode = new VehicleQrCode();

        qrCode.setVehicle(vehicle);
        qrCode.setQrIdentifier(qrIdentifier);
        qrCode.setGeneratedAt(LocalDateTime.now());
        qrCode.setStatus("ACTIVE");

        return vehicleQrCodeRepository.save(qrCode);
    }

    public List<VehicleQrCode> getAllQrCodes() {
        return vehicleQrCodeRepository.findAll();
    }

    public VehicleQrCode getQrCodeByIdentifier(String qrIdentifier) {
        return vehicleQrCodeRepository.findByQrIdentifier(qrIdentifier)
                .orElseThrow(() -> new RuntimeException("QR code not found"));
    }
}