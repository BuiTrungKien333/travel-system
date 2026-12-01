package com.travel.weather.controller;

import com.travel.common.response.ApiResponse;
import com.travel.weather.model.TripWeather;
import com.travel.weather.service.TripWeatherService;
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
@RequestMapping("/api/v1/trips/{tripId}/weather")
@Tag(name = "Weather")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasAuthority('trip:read')")
public class TripWeatherController {
    private final TripWeatherService service;

    @GetMapping
    @Operation(summary = "Get weather advisory for an owned trip",
        description = "Owner only. Returns Open-Meteo weather summary for the requested trip date (or smart default date) within the 14-day forecast window.")
    public ApiResponse<TripWeather> get(
        @PathVariable UUID tripId,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ApiResponse.success(service.get(tripId, date));
    }
}
