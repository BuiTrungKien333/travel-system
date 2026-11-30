package com.travel.user.controller;

import com.travel.common.response.ApiResponse;
import com.travel.user.service.AdminAccountService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/users")
@RequiredArgsConstructor
@Tag(name = "Admin - Users & Sessions")
@SecurityRequirement(name = "bearerAuth")
public class AdminAccountController {
    private final AdminAccountService service;

    @GetMapping
    @Operation(summary = "List user accounts",
        description = "Admin only (admin:users). Returns paginated user accounts filtered by optional search query.")
    public ApiResponse<AdminAccountService.Page> list(
        @RequestParam(required = false) String q,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.success(service.list(q, page, size));
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Update user account status or role",
        description = "Admin only (admin:users). Performs administrative account changes such as lock, unlock, or role update.")
    public ApiResponse<Void> change(@PathVariable UUID id, @Valid @RequestBody AdminAccountService.Change request) {
        service.change(id, request);
        return ApiResponse.success(null);
    }

    @GetMapping("/events")
    @Operation(summary = "List administrative account audit events",
        description = "Admin only (admin:users). Returns paginated account moderation and security audit events.")
    public ApiResponse<AdminAccountService.Events> events(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.success(service.events(page, size));
    }
}
