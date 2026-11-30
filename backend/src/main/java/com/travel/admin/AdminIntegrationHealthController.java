package com.travel.admin;

import com.travel.common.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("!test")
@RequestMapping("/api/v1/admin/integrations/health")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN') and hasAuthority('admin:system:read')")
@Tag(name = "Admin - Overview & Health")
@SecurityRequirement(name = "bearerAuth")
public class AdminIntegrationHealthController {
    private final AdminIntegrationHealthService service;

    @GetMapping
    @Operation(summary = "Get cached external integration health snapshot",
        description = "Admin only (admin:system:read). Returns the latest cached status of external providers without calling them synchronously.")
    public ApiResponse<AdminIntegrationHealthService.Snapshot> snapshot() {
        return ApiResponse.success(service.snapshot());
    }

    @PostMapping("/check")
    @Operation(summary = "Trigger active integration health checks",
        description = "Admin only (admin:system:read). Runs active probes against configured external providers and updates the cached snapshot.")
    public ApiResponse<AdminIntegrationHealthService.Trigger> triggerCheck() {
        return ApiResponse.success(service.triggerChecks());
    }
}
