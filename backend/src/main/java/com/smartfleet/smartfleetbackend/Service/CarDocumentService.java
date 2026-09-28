package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.VehicleRepository;
import com.smartfleet.smartfleetbackend.dto.CarDocumentResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class CarDocumentService {

    private static final long MAX_PDF_BYTES = 10L * 1024L * 1024L;
    private static final List<DocumentType> DOCUMENT_TYPES = List.of(
            new DocumentType("ROADWORTHINESS", "Roadworthiness"),
            new DocumentType("INSURANCE", "Insurance"),
            new DocumentType("REGISTRATION_CERTIFICATE", "Registration Certificate"),
            new DocumentType("FITNESS_CERTIFICATE", "Fitness Certificate"),
            new DocumentType("COMMERCIAL_INSURANCE", "Commercial Insurance"),
            new DocumentType("PUC_CERTIFICATE", "PUC Certificate"),
            new DocumentType("PERMIT_CERTIFICATE", "Permit Certificate"));

    private static final RowMapper<CarDocumentResponse> DOCUMENT_ROW_MAPPER =
            (rs, rowNum) -> responseFromRow(rs);

    private final JdbcTemplate jdbcTemplate;
    private final VehicleRepository vehicleRepository;
    private final String storageDirectory;

    public CarDocumentService(
            JdbcTemplate jdbcTemplate,
            VehicleRepository vehicleRepository,
            @Value("${smartfleet.documents.storage-dir:${user.home}/.smart-fleet/documents}") String storageDirectory) {
        this.jdbcTemplate = jdbcTemplate;
        this.vehicleRepository = vehicleRepository;
        this.storageDirectory = storageDirectory;
    }

    public List<CarDocumentResponse> listForVehicle(Long vehicleId) {
        ensureVehicleExists(vehicleId);
        ensureMigrationApplied();

        Map<String, CarDocumentResponse> uploaded = new LinkedHashMap<>();
        String sql = "SELECT car_document_id, vehicle_id, document_type, original_filename, "
                + "file_size_bytes, uploaded_at FROM public.car_documents WHERE vehicle_id = ?";
        jdbcTemplate.query(sql, DOCUMENT_ROW_MAPPER, vehicleId)
                .forEach(document -> uploaded.put(document.documentType(), document));

        List<CarDocumentResponse> result = new ArrayList<>(DOCUMENT_TYPES.size());
        for (DocumentType type : DOCUMENT_TYPES) {
            CarDocumentResponse stored = uploaded.get(type.code());
            result.add(stored != null ? stored : missingDocument(vehicleId, type));
        }
        return result;
    }

    @Transactional
    public CarDocumentResponse uploadOrReplace(Long vehicleId, String typeCode, MultipartFile file) {
        ensureVehicleExists(vehicleId);
        ensureMigrationApplied();
        DocumentType type = findType(typeCode);
        byte[] bytes = validateAndReadPdf(file);
        String originalFilename = safeOriginalFilename(file.getOriginalFilename());
        UUID storageKey = UUID.randomUUID();
        Path destination = safeStoragePath(storageKey);
        String oldStorageKey = findExistingStorageKey(vehicleId, type.code());

        try {
            Files.createDirectories(destination.getParent());
            Files.write(destination, bytes, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to save the PDF to configured document storage.");
        }

        String sql = "INSERT INTO public.car_documents "
                + "(vehicle_id, document_type, storage_key, original_filename, file_size_bytes, uploaded_at) "
                + "VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP) "
                + "ON CONFLICT (vehicle_id, document_type) DO UPDATE SET "
                + "storage_key = EXCLUDED.storage_key, original_filename = EXCLUDED.original_filename, "
                + "file_size_bytes = EXCLUDED.file_size_bytes, uploaded_at = CURRENT_TIMESTAMP "
                + "RETURNING car_document_id, vehicle_id, document_type, original_filename, file_size_bytes, uploaded_at";
        try {
            CarDocumentResponse saved = jdbcTemplate.queryForObject(
                    sql, DOCUMENT_ROW_MAPPER, vehicleId, type.code(), storageKey,
                    originalFilename, (long) bytes.length);
            if (oldStorageKey != null && !oldStorageKey.equals(storageKey.toString())) {
                deleteOldFileAfterCommit(oldStorageKey);
            }
            return saved;
        } catch (DataAccessException exception) {
            deleteFileQuietly(destination);
            throw exception;
        }
    }

    public Path findPdf(Long vehicleId, String typeCode) {
        ensureVehicleExists(vehicleId);
        ensureMigrationApplied();
        DocumentType type = findType(typeCode);
        List<String> keys = jdbcTemplate.query(
                "SELECT storage_key::text FROM public.car_documents WHERE vehicle_id = ? AND document_type = ?",
                (rs, rowNum) -> rs.getString(1), vehicleId, type.code());
        if (keys.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "This vehicle has no uploaded PDF for that document type.");
        }
        UUID storageKey;
        try {
            storageKey = UUID.fromString(keys.getFirst());
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "The stored PDF reference is invalid.");
        }
        Path file = safeStoragePath(storageKey);
        if (!Files.isRegularFile(file)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "The stored PDF file was not found.");
        }
        return file;
    }

    private void ensureVehicleExists(Long vehicleId) {
        if (vehicleId == null || !vehicleRepository.existsById(vehicleId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Vehicle not found.");
        }
    }

    private void ensureMigrationApplied() {
        Boolean exists = jdbcTemplate.execute((ConnectionCallback<Boolean>) connection -> {
            try (ResultSet tables = connection.getMetaData().getTables(
                    connection.getCatalog(), "public", "car_documents", new String[]{"TABLE"})) {
                return tables.next();
            }
        });
        if (!Boolean.TRUE.equals(exists)) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Vehicle Documents is prepared but its approved database migration has not been applied yet.");
        }
    }

    private DocumentType findType(String code) {
        return DOCUMENT_TYPES.stream()
                .filter(type -> type.code().equalsIgnoreCase(code))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Unsupported vehicle document type."));
    }

    private static byte[] validateAndReadPdf(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select a PDF file to upload.");
        }
        if (file.getSize() > MAX_PDF_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "PDF files must be 10 MB or smaller.");
        }
        String name = file.getOriginalFilename();
        if (name == null || !name.toLowerCase().endsWith(".pdf")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only PDF files are accepted.");
        }
        try {
            byte[] bytes = file.getBytes();
            int end = bytes.length;
            while (end > 0 && Character.isWhitespace((char) (bytes[end - 1] & 0xff))) {
                end--;
            }
            boolean hasPdfHeader = bytes.length >= 5 && bytes[0] == '%' && bytes[1] == 'P'
                    && bytes[2] == 'D' && bytes[3] == 'F' && bytes[4] == '-';
            boolean hasPdfEndMarker = end >= 5 && bytes[end - 5] == '%' && bytes[end - 4] == '%'
                    && bytes[end - 3] == 'E' && bytes[end - 2] == 'O' && bytes[end - 1] == 'F';
            if (!hasPdfHeader || !hasPdfEndMarker) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The selected file is not a valid PDF.");
            }
            return bytes;
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unable to read the selected PDF.");
        }
    }

    private static String safeOriginalFilename(String filename) {
        String basename = filename.replace('\\', '/');
        int slash = basename.lastIndexOf('/');
        if (slash >= 0) basename = basename.substring(slash + 1);
        basename = basename.replaceAll("[\\p{Cntrl}]", "").trim();
        if (basename.isBlank()) basename = "document.pdf";
        return basename.length() <= 255 ? basename : basename.substring(basename.length() - 255);
    }

    private Path safeStoragePath(UUID storageKey) {
        Path root = Paths.get(storageDirectory).toAbsolutePath().normalize();
        Path resolved = root.resolve(storageKey + ".pdf").normalize();
        if (!resolved.startsWith(root)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid generated document storage key.");
        }
        return resolved;
    }

    private String findExistingStorageKey(Long vehicleId, String typeCode) {
        List<String> keys = jdbcTemplate.query(
                "SELECT storage_key::text FROM public.car_documents WHERE vehicle_id = ? AND document_type = ?",
                (rs, rowNum) -> rs.getString(1), vehicleId, typeCode);
        return keys.isEmpty() ? null : keys.getFirst();
    }

    private void deleteOldFileAfterCommit(String oldStorageKey) {
        UUID key;
        try {
            key = UUID.fromString(oldStorageKey);
        } catch (IllegalArgumentException ignored) {
            return;
        }
        Runnable delete = () -> deleteFileQuietly(safeStoragePath(key));
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    delete.run();
                }
            });
        } else {
            delete.run();
        }
    }

    private static void deleteFileQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException ignored) {
            // A stale PDF can be safely cleaned up later; never hide the API result.
        }
    }

    private static CarDocumentResponse responseFromRow(ResultSet rs) throws SQLException {
        String code = rs.getString("document_type");
        DocumentType type = DOCUMENT_TYPES.stream()
                .filter(candidate -> candidate.code().equals(code))
                .findFirst()
                .orElseThrow(() -> new SQLException("Unknown stored vehicle document type."));
        LocalDateTime uploadedAt = rs.getTimestamp("uploaded_at").toLocalDateTime();
        Long vehicleId = rs.getLong("vehicle_id");
        return new CarDocumentResponse(
                rs.getLong("car_document_id"), vehicleId, code, type.label(), true,
                rs.getString("original_filename"), rs.getLong("file_size_bytes"), uploadedAt,
                "/api/vehicles/" + vehicleId + "/documents/" + code + "/content");
    }

    private static CarDocumentResponse missingDocument(Long vehicleId, DocumentType type) {
        return new CarDocumentResponse(null, vehicleId, type.code(), type.label(), false,
                null, null, null, null);
    }

    private record DocumentType(String code, String label) {
    }
}