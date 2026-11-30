package com.travel.weather.controller;

import com.travel.common.response.ApiResponse;
import com.travel.trip.service.TripCalendar;
import com.travel.weather.model.CurrentWeather;
import com.travel.weather.model.WeatherForecastResult;
import com.travel.weather.service.WeatherService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import java.time.Clock;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/public/weather")
@RequiredArgsConstructor
@Slf4j(topic = "WEATHER_CONTROLLER")
@Tag(name = "Weather")
public class WeatherController {
    private final WeatherService weatherService;
    private final Clock clock;

    @GetMapping("/current")
    @Operation(summary = "Get current weather for coordinates",
        description = "Public endpoint. Returns current temperature, feels-like, humidity, wind speed, rain probability, and outdoor risk level.")
    public ResponseEntity<ApiResponse<CurrentWeather>> getCurrentWeather(
        @Parameter(description = "GPS latitude [-90.0, 90.0]", example = "16.0592") @RequestParam("latitude") @DecimalMin(
            value = "-90.0",
            message = "Vĩ độ (latitude) phải nằm trong khoảng [-90.0, 90.0]"
        ) @DecimalMax(value = "90.0", message = "Vĩ độ (latitude) phải nằm trong khoảng [-90.0, 90.0]") double latitude,
        @Parameter(description = "GPS longitude [-180.0, 180.0]", example = "108.2464") @RequestParam(
            "longitude"
        ) @DecimalMin(
            value = "-180.0",
            message = "Kinh độ (longitude) phải nằm trong khoảng [-180.0, 180.0]"
        ) @DecimalMax(
            value = "180.0",
            message = "Kinh độ (longitude) phải nằm trong khoảng [-180.0, 180.0]"
        ) double longitude
    ) {
        validateCoordinates(latitude, longitude);
        log.info("[WEATHER_CONTROLLER] Fetching current weather for coordinates: ({}, {})", latitude, longitude);
        CurrentWeather currentWeather = weatherService.getCurrentWeather(latitude, longitude);
        return ResponseEntity.ok(ApiResponse.success(currentWeather));
    }

    @GetMapping("/forecast")
    @Operation(
        summary = "Get daily weather forecast (optional hourly breakdown)",
        description = "Public endpoint. Returns daily weather summaries for a date range; pass includeHourly=true for 24-hour details per day."
    )
    public ResponseEntity<ApiResponse<WeatherForecastResult>> getWeatherForecast(
        @Parameter(description = "GPS latitude [-90.0, 90.0]", example = "16.0592") @RequestParam("latitude") @DecimalMin(
            value = "-90.0",
            message = "Vĩ độ (latitude) phải nằm trong khoảng [-90.0, 90.0]"
        ) @DecimalMax(value = "90.0", message = "Vĩ độ (latitude) phải nằm trong khoảng [-90.0, 90.0]") double latitude,
        @Parameter(description = "GPS longitude [-180.0, 180.0]", example = "108.2464") @RequestParam(
            "longitude"
        ) @DecimalMin(
            value = "-180.0",
            message = "Kinh độ (longitude) phải nằm trong khoảng [-180.0, 180.0]"
        ) @DecimalMax(
            value = "180.0",
            message = "Kinh độ (longitude) phải nằm trong khoảng [-180.0, 180.0]"
        ) double longitude,
        @Parameter(description = "Start date (defaults to today)", example = "2026-10-01") @RequestParam(
            value = "startDate",
            required = false
        ) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
        @Parameter(description = "End date (defaults to startDate)", example = "2026-10-03") @RequestParam(
            value = "endDate",
            required = false
        ) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
        @Parameter(
            description = "Include 24-hour breakdown for each day (defaults to false)",
            example = "false"
        ) @RequestParam(value = "includeHourly", required = false, defaultValue = "false") boolean includeHourly
    ) {
        validateCoordinates(latitude, longitude);
        LocalDate start = startDate != null ? startDate : TripCalendar.today(clock);
        LocalDate end = endDate != null ? endDate : start;

        log.info(
            "[WEATHER_CONTROLLER] Fetching weather forecast for coordinates: ({}, {}) from {} to {}, includeHourly={}",
            latitude, longitude, start, end, includeHourly);
        WeatherForecastResult forecast = weatherService.getForecast(latitude, longitude, start, end);
        WeatherForecastResult responseData = includeHourly ? forecast : forecast.withoutHourlyDetails();
        return ResponseEntity.ok(ApiResponse.success(responseData));
    }

    private void validateCoordinates(double latitude, double longitude) {
        if (!Double.isFinite(latitude) || latitude < -90.0 || latitude > 90.0) {
            throw new IllegalArgumentException(
                String.format("Vĩ độ (latitude) phải nằm trong khoảng [-90.0, 90.0], nhận giá trị: %s", latitude)
            );
        }

        if (!Double.isFinite(longitude) || longitude < -180.0 || longitude > 180.0) {
            throw new IllegalArgumentException(
                String.format("Kinh độ (longitude) phải nằm trong khoảng [-180.0, 180.0], nhận giá trị: %s", longitude)
            );
        }
    }
}
