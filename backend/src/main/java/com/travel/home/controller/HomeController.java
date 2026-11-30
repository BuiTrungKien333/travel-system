package com.travel.home.controller;

import com.travel.common.response.ApiResponse;
import com.travel.home.dto.HomeDashboard;
import com.travel.home.service.HomeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/home")
@RequiredArgsConstructor
@Tag(name = "Home")
@SecurityRequirement(name = "bearerAuth")
public class HomeController {
    private final HomeService service;

    @GetMapping("/dashboard")
    @Operation(summary = "Get personalized home dashboard",
        description = "Returns current trip state (NEW, PLANNING, UPCOMING, LIVE, RETURNING), active trip summary, next stop, footprint, and recent photos.")
    public ApiResponse<HomeDashboard> dashboard() {
        return ApiResponse.success(service.get());
    }
}
