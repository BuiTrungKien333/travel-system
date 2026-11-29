package com.travel.maps.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record NavigationResponse(
    UUID routeId, Instant generatedAt, NavigationRequest.Vehicle vehicle,
    List<NavigationRequest.Position> waypoints, List<UUID> placeIds,
    double distanceMeters, double durationSeconds, String provider, String preference,
    Availability dataAvailability, List<Leg> legs, List<String> attributions
) {
    public record Availability(String speedLimits, String roadAlerts) {}
    public record Point(double latitude, double longitude) {}
    public record Leg(double distanceMeters, double durationSeconds, List<Point> geometry, List<Step> steps) {}
    public record Step(int fromIndex, int toIndex, double distanceMeters, double durationSeconds, Maneuver maneuver) {}
    public record Maneuver(String type, List<String> streets, Integer roundaboutExit) {}
}
