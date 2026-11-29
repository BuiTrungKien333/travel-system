package com.travel.maps.controller;

import com.travel.common.response.ApiResponse;
import com.travel.maps.dto.NavigationRequest;
import com.travel.maps.dto.NavigationResponse;
import com.travel.maps.service.NavigationService;
import com.travel.security.util.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/navigation")
public class NavigationController {
    private final NavigationService navigation;

    @PostMapping("/routes")
    public ApiResponse<NavigationResponse> route(@Valid @RequestBody NavigationRequest request) {
        return ApiResponse.success(navigation.route(SecurityUtils.getCurrentUserId(), request));
    }
}
