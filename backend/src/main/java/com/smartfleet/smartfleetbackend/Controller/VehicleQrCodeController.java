package com.smartfleet.smartfleetbackend.Controller;

import com.smartfleet.smartfleetbackend.Service.VehicleQrCodeService;
import com.smartfleet.smartfleetbackend.entity.VehicleQrCode;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/vehicle-qr")
public class VehicleQrCodeController {

    private final VehicleQrCodeService vehicleQrCodeService;

    public VehicleQrCodeController(VehicleQrCodeService vehicleQrCodeService) {
        this.vehicleQrCodeService = vehicleQrCodeService;
    }

    @GetMapping
    public List<VehicleQrCode> getAllQrCodes() {
        return vehicleQrCodeService.getAllQrCodes();
    }

    @PostMapping
    public VehicleQrCode addQrCode(
            @RequestParam Long vehicleId,
            @RequestParam String qrIdentifier) {

        return vehicleQrCodeService.addQrCode(vehicleId, qrIdentifier);
    }

    @GetMapping("/scan")
    public VehicleQrCode scanQrCode(
            @RequestParam String qrIdentifier) {

        return vehicleQrCodeService.getQrCodeByIdentifier(qrIdentifier);
    }
}