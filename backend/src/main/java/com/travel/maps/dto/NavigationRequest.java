package com.travel.maps.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record NavigationRequest(
    @NotNull @Valid Position origin,
    @NotNull Vehicle vehicle,
    @Size(min = 1, max = 24) List<@NotNull @Valid Position> destinations,
    @Valid Trip trip
) {
    public enum Vehicle { DRIVE, TWO_WHEELER }

    public record Position(
        @Size(max = 200) String name,
        @NotNull @DecimalMin("7") @DecimalMax("24") Double latitude,
        @NotNull @DecimalMin("102") @DecimalMax("114") Double longitude
    ) {}

    public record Trip(
        @NotNull UUID tripId,
        @NotNull LocalDate date,
        @NotNull @Min(0) @Max(24) Integer nextStopIndex,
        @NotEmpty @Size(max = 24) List<@NotNull UUID> expectedPlaceIds,
        Boolean includeDayOrigin
    ) {}

    @JsonIgnore
    @AssertTrue(message = "Supply either destinations or a saved trip day")
    public boolean isSingleMode() {
        return (trip == null) != (destinations == null);
    }
}
