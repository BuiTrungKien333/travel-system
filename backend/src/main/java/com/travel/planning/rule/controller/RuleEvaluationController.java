package com.travel.planning.rule.controller;

import com.travel.common.response.ApiResponse;
import com.travel.planning.rule.dto.EvaluateItineraryRequest;
import com.travel.planning.rule.model.ItineraryEvaluationResult;
import com.travel.planning.rule.service.RuleEvaluatorService;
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
@RequestMapping({ "/api/v1/public/planning/rules", "/api/v1/planning/rules" })
@RequiredArgsConstructor
@Slf4j(topic = "RULE_EVALUATION_CONTROLLER")
@Tag(name = "Planning - Optimization & Rules")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasAuthority('planning:generate')")
public class RuleEvaluationController {
    private final RuleEvaluatorService ruleEvaluatorService;

    @PostMapping("/evaluate")
    @Operation(
        summary = "Evaluate deterministic itinerary rules",
        description = "Checks opening-hour conflicts, outdoor weather risks, and transit feasibility; enables shouldTriggerAi only when conflicts are found."
    )
    public ResponseEntity<ApiResponse<ItineraryEvaluationResult>> evaluateItinerary(
        @Valid @RequestBody EvaluateItineraryRequest request
    ) {
        log.info("[RULE_EVALUATION_CONTROLLER] Received itinerary evaluation request with {} locations", request.items().size());

        ItineraryEvaluationResult result = ruleEvaluatorService.evaluateItinerary(request.items());
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}
