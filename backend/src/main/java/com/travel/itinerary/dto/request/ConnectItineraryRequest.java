package com.travel.itinerary.dto.request;

import com.travel.maps.dto.NavigationRequest.Vehicle;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record ConnectItineraryRequest(
    @NotNull @Min(0) Long expectedTripVersion,
    Instant expectedUpdatedAt,
    @NotNull Boolean optimize,
    @NotNull Vehicle vehicle
) {}
