package com.travel.place.controller;

import com.travel.common.response.ApiResponse;
import com.travel.place.dto.PlaceDiscovery;
import com.travel.place.service.PlaceDiscoveryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/public/places")
@RequiredArgsConstructor
@Tag(name = "Places")
public class PublicPlaceController {
    private final PlaceDiscoveryService service;

    @GetMapping
    @Operation(summary = "List public places by province",
        description = "Public endpoint. Returns paginated approved places filtered by provinceId and optional query.")
    public ApiResponse<PlaceDiscovery.Page> list(
        @RequestParam UUID provinceId,
        @RequestParam(required = false) String q,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @RequestParam(defaultValue = "vi") String locale
    ) {
        return ApiResponse.success(service.suggestions(null, null, provinceId, q, page, size, locale));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get public place details",
        description = "Public endpoint. Returns localized details of an approved public place.")
    public ApiResponse<PlaceDiscovery.Detail> detail(
        @PathVariable UUID id,
        @RequestParam(defaultValue = "vi") String locale
    ) {
        return ApiResponse.success(service.publicDetail(id, locale));
    }
}
