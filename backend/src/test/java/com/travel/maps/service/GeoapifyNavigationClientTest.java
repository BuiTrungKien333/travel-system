package com.travel.maps.service;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.travel.common.exception.AppException;
import com.travel.common.exception.ErrorCode;
import com.travel.maps.dto.NavigationRequest.Position;
import com.travel.maps.dto.NavigationRequest.Vehicle;
import java.util.List;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class GeoapifyNavigationClientTest {
    private final ObjectMapper json = new ObjectMapper();
    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final GeoapifyNavigationClient client = new GeoapifyNavigationClient(
        "fixture-key", "http://provider.test", json, builder.build());
    private final List<Position> points = List.of(
        new Position(null, 21.0285, 105.8542), new Position(null, 21.0278, 105.8342));

    private ObjectNode fixture() throws Exception {
        try (var stream = new ClassPathResource("navigation/geoapify-drive-hanoi.json").getInputStream()) {
            return (ObjectNode) json.readTree(stream);
        }
    }

    @Test
    void preservesDetailedGeometryIndexesAndOnlySuppliedManeuvers() throws Exception {
        server.expect(request -> assertThat(request.getURI().getRawQuery())
                .contains("waypoints=21.0285,105.8542%7C21.0278,105.8342").doesNotContain("%257C"))
            .andExpect(queryParam("mode", "drive"))
            .andExpect(queryParam("type", "balanced"))
            .andExpect(queryParam("optimize_stops", "false"))
            .andExpect(queryParam("intermediate_waypoint_mode", "stopover"))
            .andExpect(queryParam("details", "instruction_details,route_details,polyline5,admin_areas"))
            .andRespond(withSuccess(fixture().toString(), MediaType.APPLICATION_JSON));
        var result = client.route(points, Vehicle.DRIVE, "balanced");
        assertThat(result.distanceMeters()).isEqualTo(3500);
        assertThat(result.legs()).hasSize(1);
        assertThat(result.legs().getFirst().steps()).hasSize(56);
        assertThat(result.legs().getFirst().steps().stream().filter(step -> step.maneuver() != null)).hasSize(8);
        var arrival = result.legs().getFirst().steps().getLast();
        assertThat(arrival.maneuver().type()).startsWith("DestinationReached");
        assertThat(arrival.toIndex()).isEqualTo(result.legs().getFirst().geometry().size() - 1);
        assertThat(json.writeValueAsString(result)).doesNotContain("speed_limit", "truck_limit", "Drive west.");
        server.verify();
    }

    @Test
    void twoWheelerUsesMotorcycleProfile() throws Exception {
        var response = fixture();
        ((ObjectNode) response.path("results").get(0)).put("mode", "motorcycle");
        server.expect(queryParam("mode", "motorcycle"))
            .andRespond(withSuccess(response.toString(), MediaType.APPLICATION_JSON));
        assertThat(client.route(points, Vehicle.TWO_WHEELER, "short").legs()).hasSize(1);
        server.verify();
    }

    @Test
    void rejectsWrongCountryGeometryIndexesAndCorruptedMetrics() throws Exception {
        for (String fault : List.of("country", "index", "distance", "mode", "waypoint", "geometry", "arrival")) {
            var response = fixture();
            var route = (ObjectNode) response.path("results").get(0);
            switch (fault) {
                case "country" -> route.putArray("country_code").add("kh");
                case "index" -> ((ObjectNode) route.path("legs").get(0).path("steps").get(0)).put("to_index", 999999);
                case "distance" -> route.put("distance", 999999);
                case "mode" -> route.put("mode", "walk");
                case "waypoint" -> ((ObjectNode) route.path("waypoints").get(0)).put("original_index", 1);
                case "geometry" -> ((ObjectNode) route.path("geometry").get(0).get(0)).put("lat", -1);
                case "arrival" -> ((ObjectNode) route.path("legs").get(0).path("steps").get(55)).remove("instruction");
                default -> throw new AssertionError(fault);
            }
            server.reset();
            server.expect(anything()).andRespond(withSuccess(response.toString(), MediaType.APPLICATION_JSON));
            assertThatThrownBy(() -> client.route(points, Vehicle.DRIVE, "balanced"))
                .isInstanceOfSatisfying(AppException.class, error ->
                    assertThat(error.getErrorCode()).as(fault).isEqualTo(ErrorCode.PLACE_PROVIDER_INVALID_RESPONSE));
        }
    }

    @Test
    void mapsProviderFailuresWithoutExposingKeyUrlOrBody() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).body("private provider response"));
        assertThatThrownBy(() -> client.route(points, Vehicle.DRIVE, "balanced"))
            .isInstanceOfSatisfying(AppException.class, error -> {
                assertThat(error.getErrorCode()).isEqualTo(ErrorCode.NAVIGATION_PROVIDER_QUOTA_EXHAUSTED);
                assertThat(error.getMessage()).doesNotContain("fixture-key", "provider.test", "private provider");
            });
        server.verify();
        server.reset();
        server.expect(anything()).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        assertThatThrownBy(() -> client.route(points, Vehicle.DRIVE, "balanced"))
            .isInstanceOfSatisfying(AppException.class, error ->
                assertThat(error.getErrorCode()).isEqualTo(ErrorCode.NAVIGATION_PROVIDER_UNAVAILABLE));
    }

    @Test
    void distinguishesAnUnroutableLocationFromProviderOutageWithoutExposingTheResponse() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON)
            .body("{\"statusCode\":400,\"error\":\"Bad Request\",\"message\":\"No path could be found for input\"}"));
        assertThatThrownBy(() -> client.route(points, Vehicle.DRIVE, "balanced"))
            .isInstanceOfSatisfying(AppException.class, error -> {
                assertThat(error.getErrorCode()).isEqualTo(ErrorCode.NAVIGATION_NO_ROUTE);
                assertThat(error.getMessage()).doesNotContain("fixture-key", "provider.test", "No path could");
            });
        server.verify();
        for (String body : List.of("private malformed response", "", "null")) {
            server.reset();
            server.expect(anything()).andRespond(withStatus(HttpStatus.BAD_REQUEST).body(body));
            assertThatThrownBy(() -> client.route(points, Vehicle.DRIVE, "balanced"))
                .isInstanceOfSatisfying(AppException.class, error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.NAVIGATION_PROVIDER_UNAVAILABLE));
        }
    }

    @Test
    void distinguishesTimeoutConnectivityAndInvalidCredentials() {
        for (var cause : List.of(new SocketTimeoutException("private URI and key"), new UnknownHostException("private URI and key"))) {
            server.reset();
            server.expect(anything()).andRespond(withException(cause));
            assertThatThrownBy(() -> client.route(points, Vehicle.TWO_WHEELER, "balanced"))
                .isInstanceOfSatisfying(AppException.class, error -> {
                    assertThat(error.getErrorCode()).isEqualTo(cause instanceof SocketTimeoutException
                        ? ErrorCode.NAVIGATION_PROVIDER_TIMEOUT : ErrorCode.NAVIGATION_PROVIDER_UNAVAILABLE);
                    assertThat(error.getMessage()).doesNotContain("private", "fixture-key", "provider.test");
                });
        }
        for (var status : List.of(HttpStatus.UNAUTHORIZED, HttpStatus.FORBIDDEN)) {
            server.reset();
            server.expect(anything()).andRespond(withStatus(status));
            assertThatThrownBy(() -> client.route(points, Vehicle.DRIVE, "short"))
                .isInstanceOfSatisfying(AppException.class, error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.NAVIGATION_UNAVAILABLE));
        }
    }
}
