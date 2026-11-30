package com.travel.place.controller;

import com.travel.common.response.ApiResponse;
import com.travel.place.service.MapboxAddressService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/places")
@RequiredArgsConstructor
@Tag(name = "Places")
@SecurityRequirement(name = "bearerAuth")
public class MapboxAddressController {
    private final MapboxAddressService service;

    @GetMapping("/addresses")
    @Operation(summary = "Search addresses via Mapbox geocoding",
        description = "Returns transient Mapbox address suggestions biased around optional coordinates. Response is non-cacheable.")
    public ApiResponse<MapboxAddressService.Results> search(
        @RequestParam String q,
        @RequestParam(required = false) Double latitude,
        @RequestParam(required = false) Double longitude,
        @RequestParam(defaultValue = "vi") String locale,
        HttpServletResponse response
    ) {
        response.setHeader("Cache-Control", "private, no-store");
        return ApiResponse.success(service.search(q, latitude, longitude, locale));
    }
}
