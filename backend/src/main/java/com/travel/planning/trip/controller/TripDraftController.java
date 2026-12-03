package com.travel.planning.trip.controller;

import com.travel.common.response.ApiResponse;
import com.travel.itinerary.dto.response.ItineraryResponse;
import com.travel.planning.trip.dto.*;
import com.travel.planning.trip.service.TripDraftService;
import com.travel.security.util.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile({"dev", "rag-demo", "planning-ai"})
@RequestMapping("/api/v1/trips/{tripId}/planning/drafts")
@Tag(name = "Planning - Drafts")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasAuthority('planning:generate')")
public class TripDraftController {
    private final TripDraftService service;

    public TripDraftController(TripDraftService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(
            summary = "Generate and retain an AI/fallback proposal for a planning trip",
            description = "Owner only; requires a supported province and 1–3 days. No itinerary changes. Reuse clientRequestId for retries."
    )
    public ApiResponse<TripDraftResponse> create(@PathVariable UUID tripId, @Valid @RequestBody CreateTripDraftRequest request) {
        return ApiResponse.success(service.create(SecurityUtils.getCurrentUserId(), tripId, request));
    }

    @GetMapping("/{draftId}")
    @Operation(summary = "Read an owned planning draft; proposals expire after 24 hours")
    public ApiResponse<TripDraftResponse> get(@PathVariable UUID tripId, @PathVariable UUID draftId) {
        return ApiResponse.success(service.get(SecurityUtils.getCurrentUserId(), tripId, draftId));
    }

    @GetMapping("/latest")
    @Operation(summary = "Read the latest available draft, or null when none exists")
    public ApiResponse<TripDraftResponse> latest(@PathVariable UUID tripId) {
        return ApiResponse.success(service.latest(SecurityUtils.getCurrentUserId(), tripId));
    }

    @PostMapping("/{draftId}/apply")
    @Operation(summary = "Atomically apply a stored proposal; replacing existing stops requires explicit confirmation")
    public ApiResponse<ItineraryResponse> apply(
            @PathVariable UUID tripId,
            @PathVariable UUID draftId,
            @RequestParam(defaultValue = "false") boolean replaceExisting
    ) {
        return ApiResponse.success(service.apply(SecurityUtils.getCurrentUserId(), tripId, draftId, replaceExisting));
    }
}
