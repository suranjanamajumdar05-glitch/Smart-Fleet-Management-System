package com.smartfleet.smartfleetbackend.Controller;

import com.smartfleet.smartfleetbackend.Service.CarDocumentService;
import com.smartfleet.smartfleetbackend.dto.CarDocumentResponse;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

@RestController
@RequestMapping("/api/vehicles/{vehicleId}/documents")
public class CarDocumentController {

    private final CarDocumentService carDocumentService;

    public CarDocumentController(CarDocumentService carDocumentService) {
        this.carDocumentService = carDocumentService;
    }

    @GetMapping
    public List<CarDocumentResponse> list(@PathVariable Long vehicleId) {
        return carDocumentService.listForVehicle(vehicleId);
    }

    @PutMapping("/{documentType}")
    public CarDocumentResponse uploadOrReplace(
            @PathVariable Long vehicleId,
            @PathVariable String documentType,
            @RequestParam("file") MultipartFile file) {
        return carDocumentService.uploadOrReplace(vehicleId, documentType, file);
    }

    @GetMapping("/{documentType}/content")
    public ResponseEntity<Resource> content(
            @PathVariable Long vehicleId,
            @PathVariable String documentType) {
        Path pdf = carDocumentService.findPdf(vehicleId, documentType);
        try {
            Resource resource = new UrlResource(pdf.toUri());
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_PDF)
                    .cacheControl(CacheControl.noStore())
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"vehicle-document.pdf\"")
                    .body(resource);
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "The stored PDF file was not found.");
        }
    }
}
