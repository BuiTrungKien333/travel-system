package com.travel.place.controller;

import com.travel.common.response.ApiResponse;
import com.travel.place.dto.PlaceDiscovery;
import com.travel.place.service.PlaceDiscoveryService;
import com.travel.security.util.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/places")
@RequiredArgsConstructor
@Tag(name = "Places")
@SecurityRequirement(name = "bearerAuth")
public class PlaceDiscoveryController {
    private final PlaceDiscoveryService service;

    @GetMapping("/suggestions")
    @Operation(summary = "Discover place suggestions",
        description = "Returns personalized or filtered place suggestions scoped to an optional tripId or provinceId.")
    public ApiResponse<PlaceDiscovery.Page> suggestions(
        @RequestParam(required = false) UUID tripId,
        @RequestParam(required = false) UUID provinceId,
        @RequestParam(required = false) String q,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @RequestParam(defaultValue = "vi") String locale
    ) {
        return ApiResponse.success(
            service.suggestions(SecurityUtils.getCurrentUserId(), tripId, provinceId, q, page, size, locale)
        );
    }

    @GetMapping("/{placeId}")
    @Operation(summary = "Get place details",
        description = "Returns localized place details visible to the current authenticated user.")
    public ApiResponse<PlaceDiscovery.Detail> detail(
        @PathVariable UUID placeId,
        @RequestParam(defaultValue = "vi") String locale
    ) {
        return ApiResponse.success(service.detail(SecurityUtils.getCurrentUserId(), placeId, locale));
    }
}
