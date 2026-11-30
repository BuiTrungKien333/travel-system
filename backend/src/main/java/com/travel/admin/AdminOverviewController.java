package com.travel.admin;

import com.travel.common.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@Tag(name = "Admin - Overview & Health")
@SecurityRequirement(name = "bearerAuth")
public class AdminOverviewController {
    private final AdminOverviewService service;

    @GetMapping("/overview")
    @Operation(summary = "Get admin dashboard overview metrics",
        description = "Admin only (admin:system:read). Returns aggregated user, trip, place, check-in, trend, and RAG index statistics for 7, 30, or 90 days.")
    public ApiResponse<AdminOverviewService.Overview> overview(@RequestParam(defaultValue = "30") int days) {
        return ApiResponse.success(service.overview(days));
    }

    @GetMapping("/knowledge")
    @Operation(summary = "List RAG knowledge base entries and embedding status",
        description = "Admin only (admin:catalog). Returns paginated internal catalog places with approval and vector index status filters.")
    public ApiResponse<AdminOverviewService.KnowledgePage> knowledge(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @RequestParam(required = false) String provinceCode,
        @RequestParam(required = false) String indexStatus
    ) {
        return ApiResponse.success(service.list(page, size, provinceCode, indexStatus));
    }
}
