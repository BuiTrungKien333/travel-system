package com.travel.maps.controller;

import com.travel.common.response.ApiResponse;
import com.travel.maps.dto.NavigationRequest;
import com.travel.maps.dto.NavigationResponse;
import com.travel.maps.service.NavigationService;
import com.travel.security.util.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/navigation")
@Tag(name = "Maps & Navigation")
@SecurityRequirement(name = "bearerAuth")
public class NavigationController {
    private final NavigationService navigation;

    @PostMapping("/routes")
    @Operation(summary = "Calculate turn-by-turn navigation route",
        description = "Computes the fastest available route for an owned trip day or explicit destinations using Geoapify routing with credit-budget enforcement.")
    public ApiResponse<NavigationResponse> route(@Valid @RequestBody NavigationRequest request) {
        return ApiResponse.success(navigation.route(SecurityUtils.getCurrentUserId(), request));
    }
}
