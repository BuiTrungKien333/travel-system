package com.travel.maps.controller;

import com.travel.common.response.ApiResponse;
import com.travel.maps.dto.TripDayRoute;
import com.travel.maps.service.MapboxDirectionsService.Mode;
import com.travel.maps.service.TripDayRoutingService;
import com.travel.security.util.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/trips/{tripId}/itinerary/days/{date}/route")
@Tag(name = "Itineraries")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasAuthority('itinerary:manage')")
public class TripDayRouteController {
    private final TripDayRoutingService service;

    @GetMapping
    @Operation(summary = "Preview route for a saved itinerary day",
        description = "Owner only. Computes the Mapbox route polyline and leg metrics for the day's saved stops without modifying the itinerary.")
    public ApiResponse<TripDayRoute.Response> route(
        @PathVariable UUID tripId,
        @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
        @RequestParam(required = false) Mode mode
    ) {
        return ApiResponse.success(service.route(SecurityUtils.getCurrentUserId(), tripId, date, mode));
    }

    @PostMapping("/optimize")
    @Operation(summary = "Propose optimized stop order for an itinerary day",
        description = "Owner only. Runs Held-Karp route optimization using Mapbox durations and returns a proposal without persisting changes.")
    public ApiResponse<TripDayRoute.Proposal> optimize(
        @PathVariable UUID tripId,
        @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
        @RequestParam(required = false) Mode mode
    ) {
        return ApiResponse.success(service.optimize(SecurityUtils.getCurrentUserId(), tripId, date, mode));
    }
}
