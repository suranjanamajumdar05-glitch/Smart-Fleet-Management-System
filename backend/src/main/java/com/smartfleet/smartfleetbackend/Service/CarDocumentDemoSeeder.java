package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Repository.VehicleRepository;
import com.smartfleet.smartfleetbackend.entity.Vehicle;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Configuration
@ConditionalOnProperty(prefix = "smartfleet.documents.demo-seed", name = "enabled", havingValue = "true")
public class CarDocumentDemoSeeder {
    private static final List<String> VEHICLE_CODES = List.of(
            "TRUCK-001", "TRUCK-002", "TRUCK-003", "TRUCK-004", "TRUCK-005",
            "TRUCK-006", "TRUCK-007", "TRUCK-008", "TRUCK-009", "TRUCK-010");
    private static final List<DocumentType> TYPES = List.of(
            new DocumentType("ROADWORTHINESS", "Roadworthiness"),
            new DocumentType("INSURANCE", "Insurance"),
            new DocumentType("REGISTRATION_CERTIFICATE", "Registration Certificate"),
            new DocumentType("FITNESS_CERTIFICATE", "Fitness Certificate"),
            new DocumentType("COMMERCIAL_INSURANCE", "Commercial Insurance"),
            new DocumentType("PUC_CERTIFICATE", "PUC Certificate"),
            new DocumentType("PERMIT_CERTIFICATE", "Permit Certificate"));
    private static final Charset PDF_CHARSET = Charset.forName("windows-1252");
    private static final String OLD_DEMO_NOTICE =
            "DEMO ONLY — FICTIONAL SAMPLE — NOT A REAL CERTIFICATE — NOT VALID FOR ANY PURPOSE";

    @Bean
    CommandLineRunner seedDemoCarDocuments(
            VehicleRepository vehicleRepository,
            JdbcTemplate jdbcTemplate,
            @Value("${smartfleet.documents.storage-dir}")
            String storageDirectory) {
        return args -> {
            Map<String, Vehicle> vehicles = vehicleRepository.findAll().stream()
                    .filter(vehicle -> vehicle.getVehicleCode() != null)
                    .collect(Collectors.toMap(Vehicle::getVehicleCode, Function.identity(), (first, ignored) -> first));
            List<String> missing = VEHICLE_CODES.stream().filter(code -> !vehicles.containsKey(code)).toList();
            if (!missing.isEmpty()) {
                throw new IllegalStateException("Demo seeding requires existing vehicles; missing codes: "
                        + String.join(", ", missing));
            }

            int created = 0;
            int skipped = 0;
            int refreshed = 0;
            for (String code : VEHICLE_CODES) {
                Vehicle vehicle = vehicles.get(code);
                for (DocumentType type : TYPES) {
                    List<StoredDocument> stored = jdbcTemplate.query(
                            "SELECT car_document_id, storage_key::text, original_filename "
                                    + "FROM public.car_documents WHERE vehicle_id = ? AND document_type = ?",
                            (rs, row) -> new StoredDocument(rs.getLong("car_document_id"),
                                    rs.getString("storage_key"), rs.getString("original_filename")),
                            vehicle.getVehicleId(), type.code());
                    if (!stored.isEmpty()) {
                        if (refreshOldDemoPdf(jdbcTemplate, storageDirectory, vehicle, type, stored.getFirst())) {
                            refreshed++;
                        } else {
                            skipped++;
                        }
                        continue;
                    }
                    saveSample(jdbcTemplate, storageDirectory, vehicle, type);
                    created++;
                }
            }
            System.out.println("Car document demo seeding: created " + created + ", refreshed old demo PDFs "
                    + refreshed + ", preserved other documents " + skipped + ".");
        };
    }

    private static boolean refreshOldDemoPdf(
            JdbcTemplate jdbc, String directory, Vehicle vehicle, DocumentType type, StoredDocument stored)
            throws Exception {
        String expectedName = "DEMO-" + vehicle.getVehicleCode() + "-" + type.code() + ".pdf";
        if (!expectedName.equals(stored.originalFilename())) return false;
        UUID key;
        try {
            key = UUID.fromString(stored.storageKey());
        } catch (IllegalArgumentException exception) {
            return false;
        }
        Path root = Paths.get(directory).toAbsolutePath().normalize();
        Path file = root.resolve(key + ".pdf").normalize();
        if (!file.startsWith(root) || !Files.isRegularFile(file)) return false;
        String existing = new String(Files.readAllBytes(file), PDF_CHARSET);
        if (!existing.contains(OLD_DEMO_NOTICE) || !existing.contains("SAMPLE VEHICLE DOCUMENT")) return false;

        byte[] replacement = makePdf(vehicle, type);
        Files.write(file, replacement, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        jdbc.update("UPDATE public.car_documents SET file_size_bytes = ? WHERE car_document_id = ? "
                        + "AND vehicle_id = ? AND document_type = ? AND original_filename = ?",
                (long) replacement.length, stored.documentId(), vehicle.getVehicleId(), type.code(), expectedName);
        return true;
    }

    private static void saveSample(JdbcTemplate jdbc, String directory, Vehicle vehicle, DocumentType type)
            throws Exception {
        UUID key = UUID.randomUUID();
        Path root = Paths.get(directory).toAbsolutePath().normalize();
        Path file = root.resolve(key + ".pdf").normalize();
        if (!file.startsWith(root)) throw new IllegalStateException("Unsafe generated PDF path.");
        byte[] pdf = makePdf(vehicle, type);
        Files.createDirectories(root);
        Files.write(file, pdf, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        try {
            jdbc.update("INSERT INTO public.car_documents "
                            + "(vehicle_id, document_type, storage_key, original_filename, file_size_bytes, uploaded_at) "
                            + "VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP)",
                    vehicle.getVehicleId(), type.code(), key,
                    "DEMO-" + vehicle.getVehicleCode() + "-" + type.code() + ".pdf", (long) pdf.length);
        } catch (RuntimeException error) {
            Files.deleteIfExists(file);
            throw error;
        }
    }

    private static byte[] makePdf(Vehicle vehicle, DocumentType type) {
        String model = join(vehicle.getManufacturer(), vehicle.getModel());
        List<String> lines = List.of(
                "FICTIONAL DEMO — NOT OFFICIAL",
                "",
                "SAMPLE VEHICLE DOCUMENT — DEMONSTRATION ONLY",
                "Document type: " + type.label(),
                "Vehicle registration: " + clean(vehicle.getRegistrationNumber()),
                "Vehicle code: " + clean(vehicle.getVehicleCode()),
                "Vehicle make and model: " + model,
                "Fictional sample reference: DEMO-" + vehicle.getVehicleCode() + "-" + type.code(),
                "Fictional sample date: 2026-01-15",
                "",
                "Generated demonstration content only. No inspection, insurance, registration, fitness,",
                "emissions, or permit status is confirmed by this page.",
                "Not issued by a government, insurer, inspection authority, or other organization.",
                "No real person, policy, approval, signature, seal, or logo is represented.",
                "",
                "FICTIONAL DEMONSTRATION SAMPLE ONLY");
        StringBuilder body = new StringBuilder();
        int y = 750;
        for (int i = 0; i < lines.size(); i++) {
            int size = (i == 0 || i == lines.size() - 1) ? 9 : (i == 2 ? 15 : 11);
            body.append("BT /F1 ").append(size).append(" Tf 48 ").append(y)
                    .append(" Td (").append(escape(lines.get(i))).append(") Tj ET\n");
            y -= 34;
        }
        return assemblePdf(body.toString());
    }

    private static byte[] assemblePdf(String body) {
        byte[] stream = body.getBytes(PDF_CHARSET);
        List<byte[]> objects = List.of(
                ascii("<< /Type /Catalog /Pages 2 0 R >>"),
                ascii("<< /Type /Pages /Kids [3 0 R] /Count 1 >>"),
                ascii("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>"),
                ascii("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>"),
                concat(ascii("<< /Length " + stream.length + " >>\nstream\n"), stream, ascii("endstream")));
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes("%PDF-1.4\n%\u00e2\u00e3\u00cf\u00d3\n".getBytes(PDF_CHARSET));
        List<Integer> offsets = new ArrayList<>();
        for (int i = 0; i < objects.size(); i++) {
            offsets.add(out.size());
            out.writeBytes(ascii((i + 1) + " 0 obj\n"));
            out.writeBytes(objects.get(i));
            out.writeBytes(ascii("\nendobj\n"));
        }
        int xref = out.size();
        out.writeBytes(ascii("xref\n0 6\n0000000000 65535 f \n"));
        for (int offset : offsets) out.writeBytes(ascii(String.format("%010d 00000 n \n", offset)));
        out.writeBytes(ascii("trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n" + xref + "\n%%EOF\n"));
        return out.toByteArray();
    }

    private static byte[] concat(byte[] first, byte[] second, byte[] third) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(first);
        out.writeBytes(second);
        out.writeBytes(third);
        return out.toByteArray();
    }

    private static byte[] ascii(String value) {
        return value.getBytes(StandardCharsets.ISO_8859_1);
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? "Not provided" : value;
    }

    private static String join(String first, String second) {
        String a = clean(first), b = clean(second);
        if (a.equals("Not provided")) return b;
        if (b.equals("Not provided")) return a;
        return a + " " + b;
    }

    private record DocumentType(String code, String label) {}
    private record StoredDocument(long documentId, String storageKey, String originalFilename) {}
}
