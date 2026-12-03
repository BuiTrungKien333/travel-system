package com.travel.maps;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.travel.TestcontainersConfiguration;
import com.travel.common.exception.AppException;
import com.travel.common.exception.ErrorCode;
import com.travel.maps.dto.NavigationRequest.*;
import com.travel.maps.dto.NavigationResponse.*;
import com.travel.maps.service.GeoapifyNavigationClient;
import com.travel.maps.service.GeoapifyNavigationClient.Candidate;
import com.travel.maps.service.NavigationBudget;
import com.travel.security.jwt.JwtUtils;
import com.travel.security.model.CustomUserDetails;
import com.travel.user.entity.User;
import com.travel.user.enums.Role;
import com.travel.user.repository.UserRepository;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(properties = {
    "application.maps.navigation.enabled=true", "application.maps.navigation.free-plan-confirmed=true",
    "application.maps.navigation.credit-limit=256", "application.maps.navigation.credits-per-call=64"
})
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class NavigationIntegrationTest {
    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired JwtUtils jwt;
    @Autowired NavigationBudget budget;
    @MockitoBean GeoapifyNavigationClient provider;
    private final ObjectMapper json = new ObjectMapper();
    private MockMvc mvc;
    private User owner;
    private String token;
    private UUID trip, itinerary, place;

    @BeforeEach
    void setup() {
        reset(provider);
        jdbc.update("DELETE FROM navigation_provider_usage");
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        owner = account(Role.USER);
        token = jwt.generateAccessToken(new CustomUserDetails(owner));
        trip = UUID.randomUUID();
        itinerary = UUID.randomUUID();
        place = UUID.randomUUID();
        jdbc.update("INSERT INTO trips(id,user_id,name,start_date,end_date) VALUES (?,?,?,'2026-12-01','2026-12-02')", trip, owner.getId(), "Retained trip");
        jdbc.update("INSERT INTO itineraries(id,trip_id) VALUES (?,?)", itinerary, trip);
        jdbc.update("INSERT INTO places(id,name,latitude,longitude,source,owner_id) VALUES (?,? ,21.0278,105.8342,'USER',?)", place, "Private stop", owner.getId());
        jdbc.update("INSERT INTO trip_places(trip_id,place_id) VALUES (?,?)", trip, place);
        jdbc.update("INSERT INTO itinerary_items(itinerary_id,place_id,date,sequence) VALUES (?,?,'2026-12-01',0)", itinerary, place);
        when(provider.route(anyList(), any(), anyString())).thenAnswer(invocation ->
            candidate("short".equals(invocation.getArgument(2)) ? 90 : 100));
    }

    private Candidate candidate(double seconds) {
        return new Candidate(3500, seconds, List.of(new Leg(3500, seconds,
            List.of(new Point(21.0285, 105.8542), new Point(21.0278, 105.8342)),
            List.of(new Step(1, 1, 0, 0, new Maneuver("DestinationReached", List.of(), null))))));
    }

    private User account(Role role) {
        return users.saveAndFlush(User.builder().email(UUID.randomUUID() + "@example.com")
                .fullName("Navigation test").role(role).emailVerifiedAt(Instant.now()).passwordHash("unused").build());
    }

    private String payload() throws Exception {
        return json.writeValueAsString(Map.of("origin", Map.of("latitude", 21.0285, "longitude", 105.8542),
            "vehicle", "DRIVE", "trip", Map.of("tripId", trip.toString(), "date", "2026-12-01",
                "nextStopIndex", 0, "expectedPlaceIds", List.of(place.toString()))));
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(Vehicle.class)
    void quickNavigationAcceptsTheBuiltApkContract(Vehicle vehicle) throws Exception {
        String body = json.writeValueAsString(Map.of(
            "origin", Map.of("latitude", 21.0285, "longitude", 105.8542),
            "vehicle", vehicle.name(),
            "destinations", List.of(Map.of("latitude", 21.0278, "longitude", 105.8342))));
        mvc.perform(post("/api/v1/navigation/routes").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.vehicle").value(vehicle.name()))
            .andExpect(jsonPath("$.data.provider").value("geoapify-routing"))
            .andExpect(jsonPath("$.data.preference").value("FASTEST_AVAILABLE"))
            .andExpect(jsonPath("$.data.waypoints.length()").value(2))
            .andExpect(jsonPath("$.data.placeIds.length()").value(0))
            .andExpect(jsonPath("$.data.legs[0].geometry.length()").value(2))
            .andExpect(jsonPath("$.data.legs[0].steps[0].maneuver.type").value("DestinationReached"));
        verify(provider).route(anyList(), eq(vehicle), eq("balanced"));
        verify(provider).route(anyList(), eq(vehicle), eq("short"));
    }

    @Test
    void authenticatedOwnerGetsFastestCandidateAndSavedDayIsUnchanged() throws Exception {
        mvc.perform(post("/api/v1/navigation/routes").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(payload()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.provider").value("geoapify-routing"))
            .andExpect(jsonPath("$.data.durationSeconds").value(90.0))
            .andExpect(jsonPath("$.data.placeIds[0]").value(place.toString()))
            .andExpect(jsonPath("$.data.legs[0].geometry.length()").value(2));
        assertThat(jdbc.queryForObject("SELECT visited FROM trip_places WHERE trip_id=?", Boolean.class, trip)).isFalse();
        assertThat(jdbc.queryForObject("SELECT sum(credits) FROM navigation_provider_usage", Integer.class)).isEqualTo(4);
        verify(provider).route(anyList(), eq(Vehicle.DRIVE), eq("balanced"));
        verify(provider).route(anyList(), eq(Vehicle.DRIVE), eq("short"));
    }

    @Test
    void unauthorizedGuestOtherOwnerAndStaleSnapshotNeverCallProvider() throws Exception {
        String body = payload();
        mvc.perform(post("/api/v1/navigation/routes").contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isUnauthorized());
        var guest = account(Role.GUEST);
        mvc.perform(post("/api/v1/navigation/routes").header("Authorization", "Bearer " + jwt.generateAccessToken(new CustomUserDetails(guest)))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
        var other = account(Role.USER);
        mvc.perform(post("/api/v1/navigation/routes").header("Authorization", "Bearer " + jwt.generateAccessToken(new CustomUserDetails(other)))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/navigation/routes").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(body.replace(place.toString(), UUID.randomUUID().toString())))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NAV_003"));
        verifyNoInteractions(provider);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM navigation_provider_usage", Integer.class)).isZero();
    }

    @Test
    void coordinatesAndMixedModesAreValidatedBeforeSpendingCredits() throws Exception {
        for (String body: List.of(payload().replace("21.0285", "-1"),
            payload().replace("\"vehicle\":\"DRIVE\"", "\"vehicle\":\"WALK\""),
            payload().replace("\"origin\"", "\"destinations\":[],\"origin\""))) {
            mvc.perform(post("/api/v1/navigation/routes").header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        }

        verifyNoInteractions(provider);
    }

    @Test
    void quotaIncludesExistingReservationsAndNeverCallsUpstreamWhenInsufficient() throws Exception {
        jdbc.update("INSERT INTO navigation_provider_usage(provider,credits) VALUES ('geoapify-navigation',240)");
        mvc.perform(post("/api/v1/navigation/routes").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(payload())).andExpect(status().isTooManyRequests())
            .andExpect(jsonPath("$.code").value("NAV_002"));
        verify(provider).requireConfigured();
        verifyNoMoreInteractions(provider);
        assertThat(jdbc.queryForObject("SELECT sum(credits) FROM navigation_provider_usage", Integer.class)).isEqualTo(240);
    }

    @Test
    void itineraryChangeDuringProviderIoDiscardsStaleResult() throws Exception {
        when(provider.route(anyList(), any(), eq("short"))).thenAnswer(invocation -> {
            jdbc.update("UPDATE places SET longitude=105.835 WHERE id=?", place);
            return candidate(90);
        });
        mvc.perform(post("/api/v1/navigation/routes").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(payload())).andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("NAV_003"));
    }

    @Test
    void savedReturnOriginIsAppendedWithoutReplacingCurrentPosition() throws Exception {
        jdbc.update("INSERT INTO itinerary_day_settings(id,itinerary_id,day_date,origin_name,origin_latitude,origin_longitude,departure_time,return_to_start,travel_mode) VALUES (?,?,'2026-12-01','Hotel',21.03,105.85,'08:00',true,'DRIVE')", UUID.randomUUID(), itinerary);
        mvc.perform(post("/api/v1/navigation/routes").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(payload())).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.waypoints[0].latitude").value(21.0285))
            .andExpect(jsonPath("$.data.waypoints[2].latitude").value(21.03));
        verify(provider).route(argThat(points -> points.size() == 3 && points.getLast().name().equals("Hotel")), eq(Vehicle.DRIVE), eq("balanced"));
    }

    @Test
    void dayOriginPrecedesVisitsAndReturnWithoutChangingSavedDay() throws Exception {
        jdbc.update("INSERT INTO itinerary_day_settings(id,itinerary_id,day_date,origin_name,origin_latitude,origin_longitude,departure_time,return_to_start,travel_mode) VALUES (?,?,'2026-12-01','Hotel',21.03,105.85,'08:00',true,'DRIVE')", UUID.randomUUID(), itinerary);
        String body = payload().replace("\"nextStopIndex\":0", "\"nextStopIndex\":0,\"includeDayOrigin\":true");
        mvc.perform(post("/api/v1/navigation/routes").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.waypoints.length()").value(4))
            .andExpect(jsonPath("$.data.waypoints[0].latitude").value(21.0285))
            .andExpect(jsonPath("$.data.waypoints[1].name").value("Hotel"))
            .andExpect(jsonPath("$.data.waypoints[2].latitude").value(21.0278))
            .andExpect(jsonPath("$.data.waypoints[3].name").value("Hotel"))
            .andExpect(jsonPath("$.data.placeIds[0]").value(place.toString()));
        assertThat(jdbc.queryForObject("SELECT visited FROM trip_places WHERE trip_id=?", Boolean.class, trip)).isFalse();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM itinerary_items WHERE itinerary_id=?", Integer.class, itinerary)).isEqualTo(1);
    }

    @Test
    void returnLegCanBeReroutedAfterTheLastVisit() throws Exception {
        jdbc.update("INSERT INTO itinerary_day_settings(id,itinerary_id,day_date,origin_name,origin_latitude,origin_longitude,departure_time,return_to_start,travel_mode) VALUES (?,?,'2026-12-01','Hotel',21.03,105.85,'08:00',true,'DRIVE')", UUID.randomUUID(), itinerary);
        mvc.perform(post("/api/v1/navigation/routes").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(payload().replace("\"nextStopIndex\":0", "\"nextStopIndex\":1")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.placeIds.length()").value(0))
            .andExpect(jsonPath("$.data.waypoints.length()").value(2))
            .andExpect(jsonPath("$.data.waypoints[1].name").value("Hotel"));
        verify(provider).route(argThat(points -> points.size() == 2 && points.getLast().name().equals("Hotel")), eq(Vehicle.DRIVE), eq("balanced"));
    }

    @Test
    void missingDayOriginAndProgressPastTheFinalDestinationNeverCallProvider() throws Exception {
        for (String body : List.of(
            payload().replace("\"nextStopIndex\":0", "\"nextStopIndex\":0,\"includeDayOrigin\":true"),
            payload().replace("\"nextStopIndex\":0", "\"nextStopIndex\":1"),
            payload().replace("\"nextStopIndex\":0", "\"nextStopIndex\":2"))) {
            mvc.perform(post("/api/v1/navigation/routes").header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        }

        verifyNoInteractions(provider);
    }

    @Test
    void successfulRoutesReleaseOnlyTheirOwnUnusedDistanceReserve() {
        var first = budget.reserveRoutes(1);
        var second = budget.reserveRoutes(2);
        assertThat(first.credits()).isEqualTo(24);
        assertThat(second.credits()).isEqualTo(28);
        budget.settleRoutes(first, 3500, 4000);
        assertThat(jdbc.queryForObject("SELECT credits FROM navigation_provider_usage WHERE id=?", Integer.class, first.id())).isEqualTo(4);
        assertThat(jdbc.queryForObject("SELECT credits FROM navigation_provider_usage WHERE id=?", Integer.class, second.id())).isEqualTo(28);
        budget.settleRoutes(second, 500000, 1000000);
        assertThat(jdbc.queryForObject("SELECT sum(credits) FROM navigation_provider_usage", Integer.class)).isEqualTo(15);
        budget.settleRoutes(first, 3500, 4000);
        assertThat(jdbc.queryForObject("SELECT sum(credits) FROM navigation_provider_usage", Integer.class)).isEqualTo(15);
    }

    @Test
    void failedSecondaryRouteKeepsTheValidRouteAndItsConservativeReserve() throws Exception {
        when(provider.route(anyList(), any(), eq("short")))
            .thenThrow(new AppException(ErrorCode.NAVIGATION_PROVIDER_TIMEOUT));
        mvc.perform(post("/api/v1/navigation/routes").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(payload()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.durationSeconds").value(100.0))
            .andExpect(jsonPath("$.data.placeIds[0]").value(place.toString()));
        assertThat(jdbc.queryForObject("SELECT sum(credits) FROM navigation_provider_usage", Integer.class)).isEqualTo(24);
    }

    @Test
    void failedProviderCallsKeepTheirConservativeReserveAndNeverClaimSuccess() throws Exception {
        when(provider.route(anyList(), any(), eq("balanced"))).thenThrow(new AppException(ErrorCode.NAVIGATION_PROVIDER_TIMEOUT));
        mvc.perform(post("/api/v1/navigation/routes").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(payload()))
            .andExpect(status().isGatewayTimeout()).andExpect(jsonPath("$.code").value("NAV_005"));
        assertThat(jdbc.queryForObject("SELECT sum(credits) FROM navigation_provider_usage", Integer.class)).isEqualTo(24);
        verify(provider, never()).route(anyList(), any(), eq("short"));
    }

    @Test
    void invalidBudgetInputsNeverCreateReservationsAndExpiredUsageDoesNotBlock() {
        for (int legs : List.of(0, 25, Integer.MAX_VALUE)) {
            assertThatThrownBy(() -> budget.reserveRoutes(legs)).isInstanceOfSatisfying(AppException.class,
                error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.NAVIGATION_UNAVAILABLE));
        }

        assertThat(jdbc.queryForObject("SELECT count(*) FROM navigation_provider_usage", Integer.class)).isZero();
        jdbc.update("INSERT INTO navigation_provider_usage(provider,credits,charged_at) VALUES ('geoapify-navigation',256,now()-interval '25 hours')");
        assertThat(budget.reserveRoutes(24).credits()).isEqualTo(116);
    }

    @Test
    void concurrentReservationsCannotOverspend() throws Exception {
        jdbc.update("INSERT INTO navigation_provider_usage(provider,credits) VALUES ('geoapify-navigation',208)");
        var start = new CountDownLatch(1);

        try (var pool = Executors.newFixedThreadPool(3)) {
            List<Future<Boolean>> results = new ArrayList<>();
            for (int i = 0;i < 3;i++) results.add(pool.submit(() -> {
                start.await();
                try { budget.reserveRoutes(1);return true; }
                catch (AppException error) { assertThat(error.getErrorCode()).isEqualTo(ErrorCode.NAVIGATION_QUOTA_EXHAUSTED);return false; }
            }));
            start.countDown();
            int succeeded = 0;
            for (var result: results) if (result.get(10, TimeUnit.SECONDS)) succeeded++;
            assertThat(succeeded).isEqualTo(2);
        }

        assertThat(jdbc.queryForObject("SELECT sum(credits) FROM navigation_provider_usage", Integer.class)).isEqualTo(256);
    }
}
