package com.travel.maps.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travel.common.exception.AppException;
import com.travel.common.exception.ErrorCode;
import com.travel.maps.dto.NavigationRequest.Position;
import com.travel.maps.dto.NavigationRequest.Vehicle;
import com.travel.maps.dto.NavigationResponse.*;

import java.time.Duration;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

@Service
@Slf4j
public class GeoapifyNavigationClient {
    public record Candidate(double distanceMeters, double durationSeconds, List<Leg> legs) {
    }

    private final String apiKey, baseUrl;
    private final ObjectMapper json;
    private final RestClient client;

    @Autowired
    public GeoapifyNavigationClient(
            @Value("${application.maps.geoapify.api-key:}") String apiKey,
            @Value("${application.maps.geoapify.base-url:https://api.geoapify.com}") String baseUrl,
            @Value("${application.maps.geoapify.timeout-seconds:10}") int timeout,
            ObjectMapper json) {
        this(apiKey, baseUrl, json, httpClient(timeout));
    }

    GeoapifyNavigationClient(String apiKey, String baseUrl, ObjectMapper json, RestClient client) {
        this.apiKey = apiKey;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.json = json;
        this.client = client;
    }

    private static RestClient httpClient(int timeout) {
        var factory = new SimpleClientHttpRequestFactory();
        var duration = Duration.ofSeconds(Math.clamp(timeout, 1, 15));
        factory.setConnectTimeout(duration);
        factory.setReadTimeout(duration);
        return RestClient.builder().requestFactory(factory).build();
    }

    public void requireConfigured() {
        if (!StringUtils.hasText(apiKey)) throw new AppException(ErrorCode.NAVIGATION_UNAVAILABLE);
    }

    public Candidate route(List<Position> points, Vehicle vehicle, String type) {
        requireConfigured();
        String mode = vehicle == Vehicle.DRIVE ? "drive" : "motorcycle";
        String waypoints = points.stream().map(p -> p.latitude() + "," + p.longitude())
                .collect(Collectors.joining("|"));
        String body;

        try {
            body = client.get().uri(UriComponentsBuilder.fromUriString(baseUrl).path("/v1/routing")
                    .queryParam("waypoints", waypoints).queryParam("mode", mode).queryParam("type", type)
                    .queryParam("format", "json").queryParam("units", "metric").queryParam("lang", "en")
                    .queryParam("details", "instruction_details,route_details,polyline5,admin_areas")
                    .queryParam("optimize_stops", "false").queryParam("intermediate_waypoint_mode", "stopover")
                    .queryParam("apiKey", apiKey).build().encode().toUri()).retrieve().body(String.class);
        } catch (RestClientResponseException failure) {
            int status = failure.getStatusCode().value();
            log.warn("Geoapify routing failed: status={}, vehicle={}, type={}", status, vehicle, type);
            if (status == 400 && noPath(failure.getResponseBodyAsString()))
                throw new AppException(ErrorCode.NAVIGATION_NO_ROUTE);
            throw new AppException(switch (status) {
                case 401, 403 -> ErrorCode.NAVIGATION_UNAVAILABLE;
                case 429 -> ErrorCode.NAVIGATION_PROVIDER_QUOTA_EXHAUSTED;
                default -> ErrorCode.NAVIGATION_PROVIDER_UNAVAILABLE;
            });
        } catch (RestClientException failure) {
            // Never log the exception text: it contains the key and private waypoints.
            var cause = failure.getMostSpecificCause();
            log.warn("Geoapify routing failed: cause={}, vehicle={}, type={}", cause.getClass().getSimpleName(), vehicle, type);
            throw new AppException(cause instanceof SocketTimeoutException
                    ? ErrorCode.NAVIGATION_PROVIDER_TIMEOUT : ErrorCode.NAVIGATION_PROVIDER_UNAVAILABLE);
        }

        try {
            return parse(json.readTree(body), points, mode);
        } catch (AppException failure) {
            throw failure;
        } catch (Exception failure) {
            throw invalid();
        }
    }

    static void validatePosition(Position point) {
        if (point == null || point.latitude() == null || point.longitude() == null
                || !Double.isFinite(point.latitude()) || !Double.isFinite(point.longitude())
                || point.latitude() < 7 || point.latitude() > 24 || point.longitude() < 102 || point.longitude() > 114)
            throw new AppException(ErrorCode.INVALID_ITINERARY);
    }

    private boolean noPath(String body) {
        try {
            if (body.length() > 4096) return false;
            var response = json.readTree(body);
            return response != null && "No path could be found for input".equals(response.path("message").asText());
        } catch (java.io.IOException failure) {
            return false;
        }
    }

    private Candidate parse(JsonNode root, List<Position> points, String mode) {
        JsonNode results = root.path("results");
        if (!results.isArray() || results.size() != 1) throw invalid();
        JsonNode route = results.get(0);
        if (!mode.equals(route.path("mode").asText()) || !"metric".equals(route.path("units").asText()))
            throw invalid();
        var countries = route.path("country_code");
        if (!countries.isArray() || countries.isEmpty()) throw invalid();
        for (var country : countries) if (!"vn".equals(country.asText())) throw invalid();
        var waypoints = route.path("waypoints");
        if (!waypoints.isArray() || waypoints.size() != points.size()) throw invalid();

        for (int i = 0; i < points.size(); i++) {
            var waypoint = waypoints.get(i);
            var location = waypoint.path("location");
            if (!waypoint.path("original_index").canConvertToInt() || waypoint.path("original_index").intValue() != i
                    || !location.isArray() || location.size() != 2
                    || Math.abs(coordinate(location.get(0)) - points.get(i).longitude()) > 0.00001
                    || Math.abs(coordinate(location.get(1)) - points.get(i).latitude()) > 0.00001) throw invalid();
        }

        var rawLegs = route.path("legs");
        var geometry = route.path("geometry");
        if (!rawLegs.isArray() || rawLegs.size() != points.size() - 1
                || !geometry.isArray() || geometry.size() != rawLegs.size()) throw invalid();
        List<Leg> legs = new ArrayList<>();
        double totalDistance = 0, totalTime = 0;

        for (int i = 0; i < rawLegs.size(); i++) {
            var leg = rawLegs.get(i);
            var rawGeometry = geometry.get(i);
            if (!rawGeometry.isArray() || rawGeometry.isEmpty() || rawGeometry.size() > 200000) throw invalid();
            List<Point> positions = new ArrayList<>();

            for (var position : rawGeometry) {
                double lat = coordinate(position.path("lat")), lon = coordinate(position.path("lon"));
                if (lat < 7 || lat > 24 || lon < 102 || lon > 114) throw invalid();
                positions.add(new Point(lat, lon));
            }

            var rawSteps = leg.path("steps");
            if (!rawSteps.isArray() || rawSteps.isEmpty() || rawSteps.size() > 20000) throw invalid();
            List<Step> steps = new ArrayList<>();
            double stepDistance = 0, stepTime = 0;

            for (var step : rawSteps) {
                int from = index(step.path("from_index")), to = index(step.path("to_index"));
                if (from < 0 || to < from || to >= positions.size()) throw invalid();
                double distance = metric(step, "distance"), time = metric(step, "time");
                var instruction = step.path("instruction");
                Maneuver maneuver = null;

                if (instruction.isObject()) {
                    String instructionType = instruction.path("type").asText();
                    if (instructionType.isBlank() || instructionType.length() > 100) throw invalid();
                    List<String> streets = new ArrayList<>();
                    var rawStreets = instruction.path("streets");

                    if (rawStreets.isArray()) {
                        if (rawStreets.size() > 20) throw invalid();
                        for (var street : rawStreets) {
                            if (!street.isTextual() || street.asText().length() > 500) throw invalid();
                            streets.add(street.asText());
                        }
                    }

                    var exit = instruction.path("roundabout_exit");
                    Integer exitNumber = exit.isMissingNode() || exit.isNull() ? null : index(exit);
                    if (exitNumber != null && (exitNumber < 1 || exitNumber > 100)) throw invalid();
                    maneuver = new Maneuver(instructionType, List.copyOf(streets), exitNumber);
                }

                steps.add(new Step(from, to, distance, time, maneuver));
                stepDistance += distance;
                stepTime += time;
            }

            double distance = metric(leg, "distance"), time = metric(leg, "time");
            if (Math.abs(stepDistance - distance) > Math.max(Math.max(1, steps.size()), distance * 0.005)
                    || Math.abs(stepTime - time) > Math.max(1, steps.size())) throw invalid();
            legs.add(new Leg(distance, time, List.copyOf(positions), List.copyOf(steps)));
            totalDistance += distance;
            totalTime += time;
        }

        double distance = metric(route, "distance"), time = metric(route, "time");
        if (distance > 5000000 || Math.abs(totalDistance - distance) > Math.max(1, legs.size())
                || Math.abs(totalTime - time) > Math.max(1, legs.size())) throw invalid();
        var lastLeg = legs.getLast();
        var arrival = lastLeg.steps().getLast();
        if (arrival.maneuver() == null || !arrival.maneuver().type().startsWith("DestinationReached")
                || arrival.toIndex() != lastLeg.geometry().size() - 1) throw invalid();
        return new Candidate(distance, time, List.copyOf(legs));
    }

    private static int index(JsonNode value) {
        if (!value.isIntegralNumber() || !value.canConvertToInt()) throw invalid();
        return value.intValue();
    }

    private static double coordinate(JsonNode value) {
        if (!value.isNumber() || !Double.isFinite(value.doubleValue())) throw invalid();
        return value.doubleValue();
    }

    private static double metric(JsonNode node, String name) {
        double value = coordinate(node.path(name));
        if (value < 0) throw invalid();
        return value;
    }

    private static AppException invalid() {
        return new AppException(ErrorCode.PLACE_PROVIDER_INVALID_RESPONSE);
    }
}
