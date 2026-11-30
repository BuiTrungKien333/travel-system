package com.travel.itinerary.service;

import com.travel.common.exception.AppException;
import com.travel.common.exception.ErrorCode;
import com.travel.itinerary.dto.request.ConnectItineraryRequest;
import com.travel.itinerary.dto.request.ItineraryStopRequest;
import com.travel.itinerary.dto.request.SaveItineraryDayRequest;
import com.travel.itinerary.dto.response.ItineraryConnectionsResponse;
import com.travel.itinerary.dto.response.ItineraryResponse;
import com.travel.itinerary.dto.response.ItineraryResponse.ItineraryDayResponse;
import com.travel.itinerary.dto.response.ItineraryResponse.ItineraryStopResponse;
import com.travel.maps.dto.NavigationRequest;
import com.travel.maps.dto.NavigationRequest.Position;
import com.travel.maps.dto.NavigationResponse;
import com.travel.maps.service.NavigationService;
import com.travel.place.entity.Place;
import com.travel.planning.algorithm.HeldKarpSolver;
import com.travel.planning.algorithm.model.TspRequest;
import com.travel.trip.entity.TripPlace;
import com.travel.trip.repository.TripPlaceRepository;
import com.travel.trip.repository.TripRepository;
import com.travel.trip.service.TripCalendar;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class ItineraryConnectionService {
    private final ItineraryService itineraries;
    private final TripRepository trips;
    private final TripPlaceRepository tripPlaces;
    private final HeldKarpSolver solver;
    private final NavigationService navigation;
    private final PlatformTransactionManager transactions;
    private final Clock clock;
    private final Map<RouteKey, CachedRoute> routeCache = new LinkedHashMap<>(16, 0.75f, true);

    private record RouteKey(UUID owner, UUID tripId, NavigationRequest.Vehicle vehicle,
                            List<Position> points, List<UUID> placeIds) {}
    private record CachedRoute(NavigationResponse route, Instant expiresAt) {}

    private record Snapshot(ItineraryResponse itinerary, long version, Set<UUID> visited,
                            Map<LocalDate, String> optimizations) {}

    public ItineraryConnectionsResponse connect(UUID owner, UUID tripId, ConnectItineraryRequest request) {
        var transaction = new TransactionTemplate(transactions);
        var snapshot = Objects.requireNonNull(transaction.execute(status -> prepare(owner, tripId, request)));
        List<ItineraryConnectionsResponse.Day> days = new ArrayList<>();
        // Routing and quota reservations must run after the itinerary transaction commits.
        for (var day : snapshot.itinerary().days()) {
            NavigationResponse route = null;
            String error = null;
            if (day.stops().size() > 1) {
                try {
                    route = route(owner, tripId, day, request.vehicle());
                } catch (AppException failure) {
                    var code = failure.getErrorCode();
                    if (!code.getCode().startsWith("NAV_") && code != ErrorCode.PLACE_PROVIDER_INVALID_RESPONSE
                        && code != ErrorCode.INVALID_ITINERARY) throw failure;
                    error = code.getCode();
                }
            }
            days.add(new ItineraryConnectionsResponse.Day(day.date(),
                snapshot.optimizations().get(day.date()), route, error));
        }
        transaction.executeWithoutResult(status -> {
            var current = trips.lockOwnedTrip(tripId, owner)
                .orElseThrow(() -> new AppException(ErrorCode.TRIP_NOT_FOUND));
            if (current.getVersion() != snapshot.version()
                || !Objects.equals(itineraries.get(owner, tripId).updatedAt(), snapshot.itinerary().updatedAt())
                || !visited(tripId).equals(snapshot.visited())) throw new AppException(ErrorCode.ITINERARY_CHANGED);
        });
        return new ItineraryConnectionsResponse(snapshot.itinerary(), List.copyOf(days));
    }

    private Snapshot prepare(UUID owner, UUID tripId, ConnectItineraryRequest request) {
        var trip = trips.lockOwnedTrip(tripId, owner)
            .orElseThrow(() -> new AppException(ErrorCode.TRIP_NOT_FOUND));
        var base = itineraries.get(owner, tripId);
        if (!Objects.equals(request.expectedTripVersion(), trip.getVersion())
            || !Objects.equals(request.expectedUpdatedAt(), base.updatedAt()))
            throw new AppException(ErrorCode.ITINERARY_CHANGED);
        var visited = visited(tripId);
        var today = TripCalendar.today(clock);
        var mode = TripCalendar.mode(trip.getStatus().name(), trip.getStartDate(), trip.getEndDate(), today);
        var optimizations = new HashMap<LocalDate, String>();
        for (var day : base.days()) {
            String optimization = "PRESERVED";
            if (request.optimize() && day.stops().size() > 1 && !day.date().isBefore(today)
                && !mode.equals("RECAP") && !mode.equals("CANCELLED")) {
                var ordered = optimize(day, visited);
                if (ordered == null) optimization = "LIMIT_EXCEEDED";
                else {
                    optimization = "GEOGRAPHIC_OPTIMUM";
                    if (!ids(ordered).equals(ids(day.stops()))) {
                        List<ItineraryStopRequest> stops = new ArrayList<>();
                        for (int i = 0; i < ordered.size(); i++) {
                            var stop = ordered.get(i);
                            stops.add(new ItineraryStopRequest(stop.placeId(), i,
                                visited.contains(stop.placeId()) ? stop.arrivalTime() : null,
                                stop.durationMinutes(), stop.note()));
                        }
                        base = itineraries.saveDay(owner, tripId, day.date(), new SaveItineraryDayRequest(
                            trip.getVersion(), base.updatedAt(), stops, null,
                            day.stops().stream().filter(stop -> visited.contains(stop.placeId()))
                                .map(ItineraryStopResponse::placeId).toList()));
                    }
                }
            }
            optimizations.put(day.date(), optimization);
        }
        return new Snapshot(base, trip.getVersion(), visited, Map.copyOf(optimizations));
    }

    private List<ItineraryStopResponse> optimize(ItineraryDayResponse day, Set<UUID> visited) {
        var fixed = day.stops().stream().filter(stop -> visited.contains(stop.placeId())).toList();
        var remaining = day.stops().stream().filter(stop -> !visited.contains(stop.placeId())).toList();
        if (remaining.size() < 2) {
            var ordered = new ArrayList<>(fixed);
            ordered.addAll(remaining);
            return ordered;
        }
        List<Place> places = new ArrayList<>();
        Place anchor = null;
        Place end = null;
        if (!fixed.isEmpty()) anchor = place(fixed.getLast());
        else if (day.settings() != null && day.settings().origin() != null) {
            var origin = day.settings().origin();
            if (origin.latitude() != null && origin.longitude() != null)
                anchor = Place.builder().id(UUID.randomUUID()).name(origin.name())
                    .latitude(origin.latitude()).longitude(origin.longitude()).build();
        }
        if (anchor != null) places.add(anchor);
        remaining.stream().map(ItineraryConnectionService::place).sorted(Comparator.comparing(Place::getId))
            .forEach(places::add);
        if (!fixed.isEmpty() && day.settings() != null && day.settings().returnToStart()
            && day.settings().origin() != null) {
            var origin = day.settings().origin();
            if (origin.latitude() != null && origin.longitude() != null) {
                end = Place.builder().id(UUID.randomUUID()).name(origin.name())
                    .latitude(origin.latitude()).longitude(origin.longitude()).build();
                places.add(end);
            }
        }
        if (places.size() > HeldKarpSolver.MAX_LOCATIONS) return null;
        var result = solver.solve(TspRequest.builder().places(places)
            .startPlaceId(anchor == null ? null : anchor.getId())
            .endPlaceId(end == null ? null : end.getId())
            .roundTrip(fixed.isEmpty() && anchor != null && day.settings() != null && day.settings().returnToStart())
            .build());
        var byId = remaining.stream().collect(Collectors.toMap(ItineraryStopResponse::placeId, stop -> stop));
        List<ItineraryStopResponse> ordered = new ArrayList<>(fixed);
        result.getOrderedPlaces().stream().map(Place::getId).filter(byId::containsKey).distinct()
            .forEach(id -> ordered.add(byId.get(id)));
        return ordered;
    }

    private NavigationResponse route(UUID owner, UUID tripId, ItineraryDayResponse day, NavigationRequest.Vehicle vehicle) {
        List<Position> points = new ArrayList<>();
        var settings = day.settings();
        if (settings != null && settings.origin() != null) {
            var origin = settings.origin();
            points.add(new Position(origin.name(), origin.latitude(), origin.longitude()));
        }
        day.stops().forEach(stop -> points.add(new Position(stop.name(), stop.latitude(), stop.longitude())));
        if (settings != null && settings.returnToStart() && settings.origin() != null) points.add(points.getFirst());
        if (points.size() > 25) throw new AppException(ErrorCode.NAVIGATION_UNAVAILABLE);
        var key = new RouteKey(owner, tripId, vehicle, List.copyOf(points), ids(day.stops()));
        synchronized (routeCache) {
            var cached = routeCache.get(key);
            if (cached != null && cached.expiresAt().isAfter(clock.instant())) return cached.route();
            routeCache.remove(key);
        }
        var result = navigation.route(owner,
            new NavigationRequest(points.getFirst(), vehicle, List.copyOf(points.subList(1, points.size())), null));
        var route = new NavigationResponse(result.routeId(), result.generatedAt(), result.vehicle(), result.waypoints(),
            ids(day.stops()), result.distanceMeters(), result.durationSeconds(), result.provider(), result.preference(),
            result.dataAvailability(), result.legs(), result.attributions());
        // A saved revision triggers a second browser fetch; reuse successful routes instead of charging twice.
        synchronized (routeCache) {
            routeCache.entrySet().removeIf(entry -> !entry.getValue().expiresAt().isAfter(clock.instant()));
            if (routeCache.size() >= 128) routeCache.remove(routeCache.keySet().iterator().next());
            routeCache.put(key, new CachedRoute(route, clock.instant().plus(Duration.ofMinutes(5))));
        }
        return route;
    }

    private Set<UUID> visited(UUID tripId) {
        return tripPlaces.findByTripId(tripId).stream().filter(TripPlace::isVisited)
            .map(link -> link.getPlace().getId()).collect(Collectors.toUnmodifiableSet());
    }

    private static Place place(ItineraryStopResponse stop) {
        return Place.builder().id(stop.placeId()).name(stop.name())
            .latitude(stop.latitude()).longitude(stop.longitude()).build();
    }

    private static List<UUID> ids(List<ItineraryStopResponse> stops) {
        return stops.stream().map(ItineraryStopResponse::placeId).toList();
    }
}
