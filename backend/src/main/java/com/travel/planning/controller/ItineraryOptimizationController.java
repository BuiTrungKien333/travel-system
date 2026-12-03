package com.travel.planning.controller;

import com.travel.common.response.ApiResponse;
import com.travel.planning.dto.request.ApplyRecommendationRequest;
import com.travel.planning.dto.request.MultiDayOptimizeAndAuditRequest;
import com.travel.planning.dto.request.OptimizeAndAuditRequest;
import com.travel.planning.dto.response.MultiDayOptimizeAndAuditResponse;
import com.travel.planning.dto.response.TripOptimizationResponse;
import com.travel.planning.service.TripOptimizationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/v1/public/planning/itinerary", "/api/v1/planning/itinerary"})
@RequiredArgsConstructor
@Slf4j(topic = "ITINERARY_OPTIMIZATION_CONTROLLER")
@Tag(name = "Planning - Optimization & Rules")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasAuthority('planning:generate')")
public class ItineraryOptimizationController {
    private final TripOptimizationService tripOptimizationService;

    @PostMapping("/optimize-and-audit")
    @Operation(
            summary = "Optimize and audit a single-day itinerary with AI Copilot",
            description = "Runs Held-Karp ordering, weather alignment, and deterministic rule checks with optional anchor origin and spillover detection. Triggers AI Copilot only when issues are detected."
    )
    public ResponseEntity<ApiResponse<TripOptimizationResponse>> optimizeAndAuditItinerary(
            @Valid @RequestBody OptimizeAndAuditRequest request
    ) {
        log.info(
                "[ITINERARY_CONTROLLER] Received single-day optimize-and-audit request for destination='{}', {} locations",
                request.destination(), request.locations().size());

        TripOptimizationResponse response = tripOptimizationService.optimizeAndAuditItinerary(request);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/optimize-and-audit-multiday")
    @Operation(
            summary = "Optimize and audit a multi-day itinerary with AI Copilot",
            description = "Optimizes each day independently within its time window, detects day spillover and cross-day schedule collisions, and invokes AI Copilot review when needed."
    )
    public ResponseEntity<ApiResponse<MultiDayOptimizeAndAuditResponse>> optimizeAndAuditMultiDay(
            @Valid @RequestBody MultiDayOptimizeAndAuditRequest request
    ) {
        log.info("[ITINERARY_CONTROLLER] Received multi-day optimize-and-audit request for destination='{}', {} days",
                request.destination(), request.days().size());

        MultiDayOptimizeAndAuditResponse response = tripOptimizationService.optimizeAndAuditMultiDay(request);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/apply-recommendation")
    @Operation(
            summary = "Apply a selected AI Copilot recommendation",
            description = "Applies a Human-In-The-Loop recommendation (e.g., swap place, adjust time), recalculates leg distances/durations, and re-audits the resulting schedule."
    )
    public ResponseEntity<ApiResponse<TripOptimizationResponse>> applyRecommendation(
            @Valid @RequestBody ApplyRecommendationRequest request
    ) {
        log.info("[ITINERARY_CONTROLLER] Received apply-recommendation request: actionType={}, cardId={}",
                request.actionType(), request.cardId());

        TripOptimizationResponse response = tripOptimizationService.applyCopilotRecommendation(request);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
