package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.dto.DashboardAnalysisResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.Map;

@Service
public class OcrAnalysisService {

    private final RestClient restClient;
    private final String serviceUrl;
    private final String internalApiKey;

    public OcrAnalysisService(
            @Value("${ocr.service.url:http://localhost:8000}") String serviceUrl,
            @Value("${ocr.service.api-key:}") String internalApiKey) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(90));
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
        this.serviceUrl = serviceUrl.replaceAll("/+$", "");
        this.internalApiKey = internalApiKey;
    }

    public DashboardAnalysisResponse analyze(byte[] imageBytes, String filename, String evidenceType) {
        if (internalApiKey == null || internalApiKey.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "OCR_SERVICE_CONFIGURATION_MISSING: internal OCR authentication is not configured");
        }
        ByteArrayResource image = new ByteArrayResource(imageBytes) {
            @Override
            public String getFilename() {
                return filename;
            }
        };
        MultipartBodyBuilder form = new MultipartBodyBuilder();
        form.part("file", image)
                .filename(filename)
                .contentType(MediaType.APPLICATION_OCTET_STREAM);
        form.part("evidenceType", evidenceType);
        try {
            Map<String, Object> payload = restClient.post()
                    .uri(serviceUrl + "/analyze-dashboard")
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .header("X-Internal-Service-Key", internalApiKey)
                    .body(form.build())
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            DashboardAnalysisResponse response = toResponse(payload);
            if (response == null || !response.success()
                    || response.odometerKm() == null || response.fuelPercentage() == null
                    || !Double.isFinite(response.odometerKm()) || response.odometerKm() < 0
                    || !Double.isFinite(response.fuelPercentage())
                    || response.fuelPercentage() < 0 || response.fuelPercentage() > 100) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "DASHBOARD_DATA_NOT_FOUND: analysis returned invalid dashboard readings");
            }
            return response;
        } catch (RestClientResponseException exception) {
            String detail = exception.getResponseBodyAsString();
            String code = errorField(detail, "code");
            String message = errorField(detail, "message");
            String reason = code == null ? "OCR_SERVICE_REJECTED: " + safeFallback(exception.getStatusCode().value())
                    : code + ": " + (message == null ? "Dashboard analysis was rejected" : message);
            HttpStatus status = HttpStatus.resolve(exception.getStatusCode().value());
            throw new ResponseStatusException(status == null ? HttpStatus.BAD_GATEWAY : status, reason);
        } catch (ResourceAccessException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "OCR_SERVICE_UNAVAILABLE: dashboard analysis service could not be reached");
        }
    }

    private DashboardAnalysisResponse toResponse(Map<String, Object> payload) {
        if (payload == null) return null;
        return new DashboardAnalysisResponse(
                Boolean.TRUE.equals(payload.get("success")),
                payload.get("odometer_km") instanceof Number odometer ? odometer.doubleValue() : null,
                payload.get("fuel_percentage") instanceof Number fuel ? fuel.doubleValue() : null);
    }

    private String errorField(String body, String field) {
        if (body == null) return null;
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("\\\"" + field + "\\\"\\s*:\\s*\\\"([^\\\"]*)\\\"")
                .matcher(body);
        return matcher.find() ? matcher.group(1) : null;
    }

    private String safeFallback(int status) {
        return status == 413 ? "Image is too large" : "Dashboard image was rejected";
    }
}
