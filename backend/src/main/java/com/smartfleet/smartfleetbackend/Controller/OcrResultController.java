package com.smartfleet.smartfleetbackend.Controller;

import com.smartfleet.smartfleetbackend.Service.OcrResultService;
import com.smartfleet.smartfleetbackend.entity.OcrResult;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ocr")
public class OcrResultController {

    private final OcrResultService ocrResultService;

    public OcrResultController(OcrResultService ocrResultService) {
        this.ocrResultService = ocrResultService;
    }

    @PostMapping("/result")
    public OcrResult saveOcrResult(
            @RequestParam Long evidenceId,
            @RequestParam(required = false) String extractedOdometerReading,
            @RequestParam(required = false) String extractedSpeedReading,
            @RequestParam(required = false) String extractedFuelLevel,
            @RequestParam(required = false) String rawText,
            @RequestParam(required = false) String extractedDataJson,
            @RequestParam(required = false) Double confidenceScore,
            @RequestParam(required = false) Double ocrConfidenceScore,
            @RequestParam(required = false) Double cvConfidenceScore,
            @RequestParam(required = false) String status) {

        return ocrResultService.saveOcrResult(
                evidenceId,
                extractedOdometerReading,
                extractedSpeedReading,
                extractedFuelLevel,
                rawText,
                extractedDataJson,
                confidenceScore,
                ocrConfidenceScore,
                cvConfidenceScore,
                status
        );
    }

    @GetMapping("/evidence/{evidenceId}")
    public OcrResult getOcrResult(
            @PathVariable Long evidenceId) {

        return ocrResultService.getOcrResult(evidenceId);
    }
}