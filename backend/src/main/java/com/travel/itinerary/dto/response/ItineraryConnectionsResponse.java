package com.travel.itinerary.dto.response;

import com.travel.maps.dto.NavigationResponse;
import java.time.LocalDate;
import java.util.List;

public record ItineraryConnectionsResponse(ItineraryResponse itinerary, List<Day> days) {
    public record Day(LocalDate date, String optimization, NavigationResponse route, String routeErrorCode) {}
}
