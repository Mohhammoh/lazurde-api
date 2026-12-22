package com.lazurde.einvoice;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PlatformController {
    public record PlatformStatus(String application, String environment, String regulatoryStatus, boolean submissionsEnabled) {}

    @Operation(summary = "Read non-sensitive platform capabilities", description = "No regulatory validation or submission is performed.")
    @GetMapping("/api/v1/platform/status")
    public PlatformStatus status() {
        return new PlatformStatus("Lazurde E-Invoice Platform", "DEVELOPMENT", "NOT_VALIDATED", false);
    }
}
