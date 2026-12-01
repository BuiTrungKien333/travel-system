package com.travel.planning.controller;

import com.travel.common.response.ApiResponse;
import com.travel.planning.dto.request.OptimizeRouteRequest;
import com.travel.planning.dto.response.TspOptimizeResponse;
import com.travel.planning.service.TspOptimizationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({ "/api/v1/public/planning/tsp", "/api/v1/planning/tsp" })
@RequiredArgsConstructor
@Tag(name = "Planning - Optimization & Rules")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasAuthority('planning:generate')")
public class TspOptimizationController {
    private final TspOptimizationService service;

    @PostMapping("/optimize")
    @Operation(summary = "Optimize place visit order using Held-Karp TSP",
        description = "Computes an optimal visit sequence across submitted locations without persisting changes. Requires planning:generate permission.")
    public ResponseEntity<ApiResponse<TspOptimizeResponse>> optimizeRoute(@Valid @RequestBody OptimizeRouteRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Tối ưu hóa lộ trình thành công", service.optimize(request)));
    }
}
