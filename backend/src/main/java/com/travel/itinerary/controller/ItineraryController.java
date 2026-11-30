package com.travel.itinerary.controller;

import com.travel.common.response.ApiResponse;
import com.travel.itinerary.dto.request.ApplyItineraryOptimizationRequest;
import com.travel.itinerary.dto.request.ConnectItineraryRequest;
import com.travel.itinerary.dto.request.SaveItineraryDayRequest;
import com.travel.itinerary.dto.request.SaveItineraryRequest;
import com.travel.itinerary.dto.request.UpdateDayScheduleRequest;
import com.travel.itinerary.dto.response.ItineraryOptimizationResponse;
import com.travel.itinerary.dto.response.ItineraryConnectionsResponse;
import com.travel.itinerary.dto.response.ItineraryResponse;
import com.travel.itinerary.service.DayScheduleService;
import com.travel.itinerary.service.ItineraryConnectionService;
import com.travel.itinerary.service.ItineraryService;
import com.travel.security.util.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/trips/{tripId}/itinerary")
@RequiredArgsConstructor
@Tag(name = "Trip Itinerary", description = "Read, save, optimize and explicitly apply a trip itinerary")
public class ItineraryController {

    private final ItineraryService service;
    private final DayScheduleService daySchedules;
    private final ItineraryConnectionService connections;

    @PostMapping("/connect")
    @Operation(summary = "Connect saved itinerary days and optionally optimize geographic stop order",
        description = "Checks ownership and revisions, preserves visited stops, then requests Geoapify outside the save transaction. Provider errors are returned per day without discarding the saved itinerary.")
    public ApiResponse<ItineraryConnectionsResponse> connect(
        @PathVariable UUID tripId, @Valid @RequestBody ConnectItineraryRequest request
    ) {
        return ApiResponse.success(connections.connect(SecurityUtils.getCurrentUserId(), tripId, request));
    }

    @PutMapping("/days/{date}/schedule")
    @Operation(
        summary = "Update departure settings and visit durations",
        description = "Calculates arrival times from Mapbox outside a DB transaction, then atomically saves with revision checks. Missing route data leaves unknown arrivals unset."
    )
    public ApiResponse<ItineraryResponse> updateSchedule(
        @PathVariable UUID tripId,
        @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
        @Valid @RequestBody UpdateDayScheduleRequest request
    ) {
        return ApiResponse.success(daySchedules.update(SecurityUtils.getCurrentUserId(), tripId, date, request));
    }

    @GetMapping
    @Operation(
        summary = "Get the current multi-day itinerary",
        description = "Days are grouped by planned date; each stop has an explicit sequence, local arrival timestamp, duration and note."
    )
    public ApiResponse<ItineraryResponse> get(@PathVariable UUID tripId) {
        return ApiResponse.success(service.get(SecurityUtils.getCurrentUserId(), tripId));
    }

    @PutMapping
    @Operation(
        summary = "Replace the current itinerary",
        description = "The submitted days and stops replace the saved schedule atomically. Use an empty days list to clear it."
    )
    public ApiResponse<ItineraryResponse> save(
        @PathVariable UUID tripId,
        @Valid @RequestBody SaveItineraryRequest request
    ) {
        return ApiResponse.success(service.save(SecurityUtils.getCurrentUserId(), tripId, request));
    }

    @PutMapping("/days/{date}")
    @Operation(
        summary = "Save one itinerary day",
        description = "Replaces one day's schedule with revision checks. Saved departure settings recalculate arrivals after route or duration changes; visited stops today stay unchanged. Removed stops stay in the trip."
    )
    public ApiResponse<ItineraryResponse> saveDay(
        @PathVariable UUID tripId,
        @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
        @Valid @RequestBody SaveItineraryDayRequest request
    ) {
        return ApiResponse.success(daySchedules.saveDay(SecurityUtils.getCurrentUserId(), tripId, date, request));
    }

    @PostMapping("/optimize")
    @Operation(
        summary = "Optimize the saved itinerary",
        description = "Runs the existing multi-day optimization pipeline and returns a proposal without changing the saved itinerary."
    )
    public ApiResponse<ItineraryOptimizationResponse> optimize(@PathVariable UUID tripId) {
        return ApiResponse.success(service.optimize(SecurityUtils.getCurrentUserId(), tripId));
    }

    @PostMapping("/apply-optimization")
    @Operation(
        summary = "Apply an optimization proposal",
        description = "Persists the submitted proposal only after validating that it contains exactly the saved places on their original planned dates."
    )
    public ApiResponse<ItineraryResponse> applyOptimization(
        @PathVariable UUID tripId,
        @Valid @RequestBody ApplyItineraryOptimizationRequest request
    ) {
        return ApiResponse.success(service.applyOptimization(SecurityUtils.getCurrentUserId(), tripId, request));
    }
}
