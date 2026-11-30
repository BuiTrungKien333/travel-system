package com.travel.maps.controller;

import com.travel.common.response.ApiResponse;
import com.travel.maps.dto.PlaceSearchResult;
import com.travel.maps.dto.RouteRequest;
import com.travel.maps.dto.RouteResponse;
import com.travel.maps.service.GeoapifyMapsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@Validated
@RequiredArgsConstructor
@RequestMapping("/api/v1")
@Tag(name = "Maps & Navigation")
@SecurityRequirement(name = "bearerAuth")
public class PlacesController {
    private final GeoapifyMapsService mapsService;

    @GetMapping("/places/search")
    @Operation(summary = "Search places via Geoapify",
        description = "Searches places by text query with optional coordinate bias and radius (1000–50000m). Requires maps:use permission.")
    public ResponseEntity<ApiResponse<List<PlaceSearchResult>>> search(
        @RequestParam @Size(min = 2, max = 200) String query,
        @RequestParam(required = false) @DecimalMin("-90.0") @DecimalMax("90.0") Double latitude,
        @RequestParam(required = false) @DecimalMin("-180.0") @DecimalMax("180.0") Double longitude,
        @RequestParam(required = false) @Min(1000) @Max(50000) Integer radiusMeters
    ) {
        if ((latitude == null) != (longitude == null)) throw new IllegalArgumentException(
            "latitude and longitude must be provided together"
        );
        return ResponseEntity.ok(ApiResponse.success(mapsService.search(query, latitude, longitude, radiusMeters)));
    }

    @PostMapping("/routes")
    @Operation(summary = "Calculate route between coordinates",
        description = "Computes distance and duration across waypoints via Geoapify routing. Requires maps:use permission.")
    public ResponseEntity<ApiResponse<RouteResponse>> route(@Valid @RequestBody RouteRequest request) {
        return ResponseEntity.ok(ApiResponse.success(mapsService.route(request)));
    }
}
