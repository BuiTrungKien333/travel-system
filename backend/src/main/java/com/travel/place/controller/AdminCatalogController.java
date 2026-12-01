package com.travel.place.controller;

import com.travel.common.response.ApiResponse;
import com.travel.media.dto.UploadResponse;
import com.travel.media.service.MediaService;
import com.travel.place.service.AdminCatalogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/admin/catalog")
@RequiredArgsConstructor
@Tag(name = "Admin - Catalog")
@SecurityRequirement(name = "bearerAuth")
public class AdminCatalogController {
    private final AdminCatalogService service;
    private final MediaService mediaService;

    @PostMapping(value = "/images/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('admin:catalog')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Upload place sample image",
        description = "Admin only (admin:catalog). Uploads a validated catalog place image to Cloudinary.")
    public ApiResponse<UploadResponse> uploadPlaceImage(@RequestParam("file") MultipartFile file) {
        return ApiResponse.success("Place image uploaded", mediaService.uploadPlaceImage(file));
    }

    @GetMapping
    @Operation(summary = "List catalog places for administration",
        description = "Admin only (admin:catalog). Filters internal catalog places by province, review status, tag, or search query.")
    public ApiResponse<AdminCatalogService.Page> list(
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
        @RequestParam(required = false) @Pattern(regexp = "\\d{2}") String provinceCode,
        @RequestParam(defaultValue = "ALL") @Pattern(regexp = "(?i)ALL|PENDING|APPROVED|ARCHIVED") String status,
        @RequestParam(required = false) @Pattern(regexp = "[A-Za-z0-9_]{2,30}") String tag,
        @RequestParam(required = false) @Size(max = 200) String q
    ) {
        return ApiResponse.success(service.list(page, size, provinceCode, status, tag, q));
    }

    @GetMapping("/provinces")
    @Operation(summary = "List supported provinces",
        description = "Admin only (admin:catalog). Returns available province options for catalog assignment.")
    public ApiResponse<List<AdminCatalogService.ProvinceOption>> provinces() {
        return ApiResponse.success(service.provinces());
    }

    @PostMapping
    @Operation(summary = "Create catalog place entry",
        description = "Admin only (admin:catalog). Creates a new internal catalog place.")
    public ApiResponse<AdminCatalogService.Entry> create(@Valid @RequestBody AdminCatalogService.PlaceRequest request) {
        return ApiResponse.success(service.create(request));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update catalog place entry",
        description = "Admin only (admin:catalog). Updates a catalog place using optimistic version checking.")
    public ApiResponse<AdminCatalogService.Entry> update(
        @PathVariable UUID id,
        @RequestParam @Min(1) int version,
        @Valid @RequestBody AdminCatalogService.PlaceRequest request
    ) {
        return ApiResponse.success(service.update(id, request, version));
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Review or approve catalog place",
        description = "Admin only (admin:catalog). Approves or updates verification metadata for a catalog place.")
    public ApiResponse<Void> review(@PathVariable UUID id, @Valid @RequestBody AdminCatalogService.Review request) {
        service.review(id, request);
        return ApiResponse.success(null);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Archive catalog place",
        description = "Admin only (admin:catalog). Soft-archives a catalog place using its current version.")
    public ApiResponse<AdminCatalogService.Entry> archive(@PathVariable UUID id, @RequestParam @Min(1) int version) {
        return ApiResponse.success(service.archive(id, version));
    }

    @PostMapping("/{id}/restore")
    @Operation(summary = "Restore archived catalog place",
        description = "Admin only (admin:catalog). Restores an archived catalog place using its current version.")
    public ApiResponse<AdminCatalogService.Entry> restore(@PathVariable UUID id, @RequestParam @Min(1) int version) {
        return ApiResponse.success(service.restore(id, version));
    }
}
