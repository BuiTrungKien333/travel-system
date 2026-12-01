package com.travel.maps.service;

import com.travel.common.exception.AppException;
import com.travel.common.exception.ErrorCode;
import com.travel.maps.dto.NavigationRequest;
import com.travel.maps.dto.NavigationRequest.Position;
import com.travel.maps.dto.NavigationResponse;
import com.travel.maps.repository.TripRouteRepository;
import com.travel.maps.repository.TripRouteRepository.NavigationSnapshot;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class NavigationService {
    private final TripRouteRepository trips;
    private final GeoapifyNavigationClient provider;
    private final NavigationBudget budget;
    private final Clock clock;

    public NavigationResponse route(UUID owner, NavigationRequest request) {
        List<Position> waypoints = new ArrayList<>();
        waypoints.add(request.origin());
        List<UUID> placeIds = List.of();
        NavigationSnapshot before = null;
        var trip = request.trip();

        if (trip != null) {
            before = snapshot(owner, trip);
            if (before.dates().start() == null || before.dates().end() == null
                    || trip.date().isBefore(before.dates().start()) || trip.date().isAfter(before.dates().end()))
                throw new AppException(ErrorCode.INVALID_ITINERARY);
            var savedIds = before.points().stream().map(TripRouteRepository.Waypoint::placeId).toList();
            if (!savedIds.equals(trip.expectedPlaceIds())) throw new AppException(ErrorCode.NAVIGATION_CHANGED);
            var settings = before.settings();
            boolean returning = settings != null && settings.returnToStart() && settings.origin() != null;
            if (trip.nextStopIndex() > savedIds.size() || trip.nextStopIndex() == savedIds.size() && !returning)
                throw new AppException(ErrorCode.INVALID_ITINERARY);

            if (Boolean.TRUE.equals(trip.includeDayOrigin())) {
                if (trip.nextStopIndex() != 0 || settings == null || settings.origin() == null)
                    throw new AppException(ErrorCode.INVALID_ITINERARY);
                var origin = settings.origin();
                waypoints.add(new Position(origin.name(), origin.latitude(), origin.longitude()));
            }

            placeIds = List.copyOf(savedIds.subList(trip.nextStopIndex(), savedIds.size()));
            before.points().subList(trip.nextStopIndex(), savedIds.size()).forEach(point ->
                    waypoints.add(new Position(point.point().name(), point.point().latitude(), point.point().longitude())));

            if (returning) {
                var origin = settings.origin();
                waypoints.add(new Position(origin.name(), origin.latitude(), origin.longitude()));
            }
        } else waypoints.addAll(request.destinations());
        if (waypoints.size() < 2 || waypoints.size() > 25) throw new AppException(ErrorCode.INVALID_ITINERARY);
        waypoints.forEach(GeoapifyNavigationClient::validatePosition);
        provider.requireConfigured();
        var reservation = budget.reserveRoutes(waypoints.size() - 1);
        var balanced = provider.route(waypoints, request.vehicle(), "balanced");
        var selected = balanced;
        GeoapifyNavigationClient.Candidate shortRoute;
        try {
            shortRoute = provider.route(waypoints, request.vehicle(), "short");
        } catch (AppException failure) {
            switch (failure.getErrorCode()) {
                case NAVIGATION_UNAVAILABLE, NAVIGATION_PROVIDER_UNAVAILABLE, NAVIGATION_PROVIDER_TIMEOUT,
                     NAVIGATION_PROVIDER_QUOTA_EXHAUSTED, NAVIGATION_NO_ROUTE, PLACE_PROVIDER_INVALID_RESPONSE -> {
                    // Keep the reservation because the failed provider call may still be billable.
                    shortRoute = null;
                }

                default -> throw failure;
            }
        }

        if (shortRoute != null) {
            budget.settleRoutes(reservation, balanced.distanceMeters(), shortRoute.distanceMeters());
            if (shortRoute.durationSeconds() < balanced.durationSeconds()
                    || shortRoute.durationSeconds() == balanced.durationSeconds()
                    && shortRoute.distanceMeters() < balanced.distanceMeters()) {
                selected = shortRoute;
            }
        }

        if (before != null && trips.navigationSnapshot(trip.tripId(), owner, trip.date()).filter(before::equals).isEmpty())
            throw new AppException(ErrorCode.NAVIGATION_CHANGED);
        return new NavigationResponse(UUID.randomUUID(), clock.instant(), request.vehicle(), List.copyOf(waypoints),
                placeIds, selected.distanceMeters(), selected.durationSeconds(), "geoapify-routing", "FASTEST_AVAILABLE",
                new NavigationResponse.Availability("UNKNOWN", "UNKNOWN"), selected.legs(),
                List.of("Powered by Geoapify", "© OpenStreetMap contributors"));
    }

    private NavigationSnapshot snapshot(UUID owner, NavigationRequest.Trip trip) {
        return trips.navigationSnapshot(trip.tripId(), owner, trip.date())
                .orElseThrow(() -> new AppException(ErrorCode.TRIP_NOT_FOUND));
    }
}
