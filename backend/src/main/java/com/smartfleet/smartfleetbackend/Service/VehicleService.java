package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.VehicleRepository;
import com.smartfleet.smartfleetbackend.Repository.VehicleQrCodeRepository;
import com.smartfleet.smartfleetbackend.Repository.DriverVehicleAssignmentRepository;
import com.smartfleet.smartfleetbackend.Repository.TripRepository;
import com.smartfleet.smartfleetbackend.Repository.EvidenceRepository;
import com.smartfleet.smartfleetbackend.Repository.GpsRecordRepository;
import com.smartfleet.smartfleetbackend.entity.Vehicle;
import com.smartfleet.smartfleetbackend.entity.VehicleQrCode;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class VehicleService {

    private final VehicleRepository vehicleRepository;
    private final VehicleQrCodeRepository vehicleQrCodeRepository;
    private final DriverVehicleAssignmentRepository assignmentRepository;
    private final TripRepository tripRepository;
    private final EvidenceRepository evidenceRepository;
    private final GpsRecordRepository gpsRecordRepository;
    private final JdbcTemplate jdbcTemplate;

    public VehicleService(
            VehicleRepository vehicleRepository,
            VehicleQrCodeRepository vehicleQrCodeRepository,
            DriverVehicleAssignmentRepository assignmentRepository,
            TripRepository tripRepository,
            EvidenceRepository evidenceRepository,
            GpsRecordRepository gpsRecordRepository,
            JdbcTemplate jdbcTemplate) {
        this.vehicleRepository = vehicleRepository;
        this.vehicleQrCodeRepository = vehicleQrCodeRepository;
        this.assignmentRepository = assignmentRepository;
        this.tripRepository = tripRepository;
        this.evidenceRepository = evidenceRepository;
        this.gpsRecordRepository = gpsRecordRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    public Vehicle addVehicle(Vehicle vehicle) {
        validateUniqueValues(vehicle, null);
        vehicle.setCreatedAt(LocalDateTime.now());
        return vehicleRepository.save(vehicle);
    }

    public List<Vehicle> getAllVehicles() {
        return vehicleRepository.findAll();
    }

    public Vehicle getVehicle(Long id) {
        return vehicleRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Vehicle not found"));
    }

    public Vehicle updateVehicle(Long id, Vehicle vehicle) {
        Vehicle existingVehicle = getVehicle(id);
        validateUniqueValues(vehicle, id);

        existingVehicle.setVehicleCode(vehicle.getVehicleCode());
        existingVehicle.setRegistrationNumber(vehicle.getRegistrationNumber());
        existingVehicle.setManufacturer(vehicle.getManufacturer());
        existingVehicle.setModel(vehicle.getModel());
        existingVehicle.setManufactureYear(vehicle.getManufactureYear());
        existingVehicle.setFuelType(vehicle.getFuelType());
        existingVehicle.setFuelTankCapacity(vehicle.getFuelTankCapacity());
        existingVehicle.setManufacturerMileage(vehicle.getManufacturerMileage());
        existingVehicle.setOwnerExpectedMileage(vehicle.getOwnerExpectedMileage());
        existingVehicle.setStatus(vehicle.getStatus());

        return vehicleRepository.save(existingVehicle);
    }

    public Vehicle updateStatus(Long id, String status) {
        if (status == null || (!status.equalsIgnoreCase("ACTIVE") && !status.equalsIgnoreCase("INACTIVE"))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status must be ACTIVE or INACTIVE");
        }
        Vehicle vehicle = getVehicle(id);
        vehicle.setStatus(status.toUpperCase());
        return vehicleRepository.save(vehicle);
    }

    private void validateUniqueValues(Vehicle vehicle, Long currentId) {
        boolean duplicateCode = currentId == null
                ? vehicleRepository.existsByVehicleCode(vehicle.getVehicleCode())
                : vehicleRepository.existsByVehicleCodeAndVehicleIdNot(vehicle.getVehicleCode(), currentId);
        if (duplicateCode) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Vehicle code already exists");
        }

        boolean duplicateRegistration = currentId == null
                ? vehicleRepository.existsByRegistrationNumber(vehicle.getRegistrationNumber())
                : vehicleRepository.existsByRegistrationNumberAndVehicleIdNot(vehicle.getRegistrationNumber(), currentId);
        if (duplicateRegistration) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Registration number already exists");
        }
    }

    @Transactional
    public void deleteVehicle(Long id) {
        Vehicle vehicle = getVehicle(id);
        boolean hasOperationalHistory =
                !assignmentRepository.findByVehicle_VehicleId(id).isEmpty()
                        || !tripRepository.findByVehicle_VehicleId(id).isEmpty()
                        || !evidenceRepository.findByVehicle_VehicleId(id).isEmpty()
                        || !gpsRecordRepository.findByVehicle_VehicleId(id).isEmpty();

        if (hasOperationalHistory || hasCarDocuments(id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This vehicle has linked operational or document history and cannot be permanently deleted. Deactivate it instead.");
        }

        // A QR row is owned by the vehicle and can be removed with a fresh, unused vehicle.
        VehicleQrCode qrCode = vehicleQrCodeRepository.findByVehicle_VehicleId(id).orElse(null);
        if (qrCode != null) {
            vehicleQrCodeRepository.delete(qrCode);
            vehicleQrCodeRepository.flush();
        }
        vehicleRepository.delete(vehicle);
    }

    private boolean hasCarDocuments(Long vehicleId) {
        Boolean tableExists = jdbcTemplate.execute((ConnectionCallback<Boolean>) connection -> {
            try (var tables = connection.getMetaData().getTables(
                    connection.getCatalog(), "public", "car_documents", new String[] {"TABLE"})) {
                return tables.next();
            }
        });
        if (!Boolean.TRUE.equals(tableExists)) {
            return false;
        }
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM public.car_documents WHERE vehicle_id = ?)",
                Boolean.class,
                vehicleId));
    }
}
