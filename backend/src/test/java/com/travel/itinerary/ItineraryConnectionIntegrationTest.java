package com.travel.itinerary;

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
import com.travel.itinerary.dto.response.ItineraryResponse;
import com.travel.itinerary.service.ItineraryService;
import com.travel.maps.dto.NavigationRequest.Position;
import com.travel.maps.dto.NavigationResponse.*;
import com.travel.maps.service.GeoapifyNavigationClient;
import com.travel.maps.service.GeoapifyNavigationClient.Candidate;
import com.travel.security.jwt.JwtUtils;
import com.travel.security.model.CustomUserDetails;
import com.travel.user.entity.User;
import com.travel.user.enums.Role;
import com.travel.user.repository.UserRepository;
import java.time.*;
import java.util.*;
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
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(properties = {
    "application.maps.navigation.enabled=true", "application.maps.navigation.free-plan-confirmed=true",
    "application.maps.navigation.credit-limit=768", "application.maps.navigation.credits-per-call=64"
})
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ItineraryConnectionIntegrationTest {
    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired JwtUtils jwt;
    @Autowired ItineraryService itineraries;
    @MockitoBean GeoapifyNavigationClient provider;
    @MockitoBean Clock clock;
    private final ObjectMapper json = new ObjectMapper();
    private final LocalDate date = LocalDate.of(2026, 12, 7);
    private MockMvc mvc;
    private User owner;
    private UUID trip, itinerary;
    private String token;
    private List<UUID> places;

    @BeforeEach
    void setup() {
        reset(provider);
        var fixed = Clock.fixed(Instant.parse("2026-11-30T00:00:00Z"), ZoneOffset.UTC);
        when(clock.instant()).thenReturn(fixed.instant());
        when(clock.getZone()).thenReturn(fixed.getZone());
        when(clock.withZone(any())).thenAnswer(call -> fixed.withZone(call.getArgument(0)));
        jdbc.update("DELETE FROM navigation_provider_usage");
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        owner = account(Role.USER);
        token = jwt.generateAccessToken(new CustomUserDetails(owner));
        trip = UUID.randomUUID();
        itinerary = UUID.randomUUID();
        jdbc.update("INSERT INTO trips(id,user_id,name,start_date,end_date) VALUES (?,?,?,?,?)",
            trip, owner.getId(), "Connection test", date, date.plusDays(1));
        jdbc.update("INSERT INTO itineraries(id,trip_id) VALUES (?,?)", itinerary, trip);
        places = new ArrayList<>();
        // The middle saved stop is geographically beyond the last stop, so this order is not optimal.
        for (double latitude : new double[]{16.00, 16.02, 16.01}) addStop(date, latitude);
        when(provider.route(anyList(), any(), anyString())).thenAnswer(call -> candidate(call.getArgument(0)));
    }

    private User account(Role role) {
        return users.saveAndFlush(User.builder().email(UUID.randomUUID()+"@example.com")
            .fullName("Connection test").role(role).emailVerifiedAt(Instant.now()).passwordHash("unused").build());
    }

    private void addStop(LocalDate day, double latitude) {
        UUID place = UUID.randomUUID();
        jdbc.update("INSERT INTO places(id,name,latitude,longitude,source,owner_id) VALUES (?,?,?,108.2,'USER',?)",
            place, "Stop "+places.size(), latitude, owner.getId());
        jdbc.update("INSERT INTO trip_places(id,trip_id,place_id) VALUES (?,?,?)", UUID.randomUUID(), trip, place);
        int sequence = jdbc.queryForObject("SELECT count(*) FROM itinerary_items WHERE itinerary_id=? AND date=?",
            Integer.class, itinerary, day);
        jdbc.update("INSERT INTO itinerary_items(id,itinerary_id,place_id,date,sequence,duration_minutes,note) VALUES (?,?,?,?,?,45,?)",
            UUID.randomUUID(), itinerary, place, day, sequence, "Keep note "+place);
        places.add(place);
    }

    private Candidate candidate(List<Position> points) {
        assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
        List<Leg> legs = new ArrayList<>();
        for (int i=1; i<points.size(); i++) {
            var a=points.get(i-1); var b=points.get(i);
            legs.add(new Leg(1000,60,List.of(new Point(a.latitude(),a.longitude()),new Point(b.latitude(),b.longitude())),List.of()));
        }
        return new Candidate(1000*legs.size(),60*legs.size(),legs);
    }

    private String payload(boolean optimize) throws Exception {
        var base=itineraries.get(owner.getId(),trip);
        long version=jdbc.queryForObject("SELECT version FROM trips WHERE id=?",Long.class,trip);
        return json.writeValueAsString(Map.of("expectedTripVersion",version,"expectedUpdatedAt",base.updatedAt().toString(),
            "optimize",optimize,"vehicle","DRIVE"));
    }

    private ItineraryResponse connect(boolean optimize) throws Exception {
        mvc.perform(post("/api/v1/trips/"+trip+"/itinerary/connect").header("Authorization","Bearer "+token)
                .contentType(MediaType.APPLICATION_JSON).content(payload(optimize)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.days[0].route.provider").value("geoapify-routing"))
            .andExpect(jsonPath("$.data.days[0].route.legs.length()").value(2));
        return itineraries.get(owner.getId(),trip);
    }

    @Test
    void optimizesEachDayWithRealSolverPreservesMetadataAndReusesRoadRoutes() throws Exception {
        addStop(date.plusDays(1),16.04); addStop(date.plusDays(1),16.06); addStop(date.plusDays(1),16.05);
        var saved=connect(true);
        assertThat(saved.days()).hasSize(2);
        assertThat(saved.days().getFirst().stops().get(1).placeId()).isEqualTo(places.get(2));
        assertThat(saved.days().get(1).stops().get(1).placeId()).isEqualTo(places.get(5));
        assertThat(saved.days().stream().flatMap(day->day.stops().stream()))
            .allSatisfy(stop->{assertThat(stop.note()).isEqualTo("Keep note "+stop.placeId());assertThat(stop.durationMinutes()).isEqualTo(45);});
        assertThat(connect(true).updatedAt()).isEqualTo(saved.updatedAt());
        verify(provider,times(4)).route(anyList(),any(),anyString());
    }

    @Test
    void preserveModeDoesNotChangeManualOrderOrRevision() throws Exception {
        var before=itineraries.get(owner.getId(),trip);
        var after=connect(false);
        assertThat(after).isEqualTo(before);
    }

    @Test
    void visitedStopsStayInTheirOriginalOrderAndAreNotReset() throws Exception {
        jdbc.update("UPDATE trip_places SET visited=true WHERE trip_id=? AND place_id=?",trip,places.getFirst());
        var saved=connect(true);
        assertThat(saved.days().getFirst().stops().stream().map(stop->stop.placeId()))
            .containsExactly(places.get(0),places.get(2),places.get(1));
        assertThat(jdbc.queryForObject("SELECT visited FROM trip_places WHERE trip_id=? AND place_id=?",Boolean.class,
            trip,places.getFirst())).isTrue();
    }

    @Test
    void providerOutageReturnsPerDayErrorAndKeepsTheOptimizedSchedule() throws Exception {
        when(provider.route(anyList(),any(),anyString())).thenThrow(new AppException(ErrorCode.NAVIGATION_PROVIDER_TIMEOUT));
        mvc.perform(post("/api/v1/trips/"+trip+"/itinerary/connect").header("Authorization","Bearer "+token)
                .contentType(MediaType.APPLICATION_JSON).content(payload(true)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.days[0].route").doesNotExist())
            .andExpect(jsonPath("$.data.days[0].routeErrorCode").value("NAV_005"));
        assertThat(itineraries.get(owner.getId(),trip).days().getFirst().stops().get(1).placeId()).isEqualTo(places.get(2));
    }

    @Test
    void quotaExhaustionReturnsAnUnavailableRouteWithoutCallingProvider() throws Exception {
        jdbc.update("INSERT INTO navigation_provider_usage(provider,credits,charged_at) VALUES ('geoapify-navigation',768,?)",
            OffsetDateTime.ofInstant(clock.instant(),ZoneOffset.UTC));
        mvc.perform(post("/api/v1/trips/"+trip+"/itinerary/connect").header("Authorization","Bearer "+token)
            .contentType(MediaType.APPLICATION_JSON).content(payload(true)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.days[0].route").doesNotExist())
            .andExpect(jsonPath("$.data.days[0].routeErrorCode").value("NAV_002"));
        verify(provider).requireConfigured();
        verify(provider,never()).route(anyList(),any(),anyString());
    }

    @Test
    void savedOriginAndReturnAreIncludedInRoutingWithoutMovingStopsBetweenDays() throws Exception {
        jdbc.update("INSERT INTO itinerary_day_settings(id,itinerary_id,day_date,origin_name,origin_latitude,origin_longitude,departure_time,return_to_start) VALUES (?,?,?,'Hotel',16.005,108.2,'08:00',true)",
            UUID.randomUUID(),itinerary,date);
        when(provider.route(anyList(),any(),anyString())).thenAnswer(call->{
            List<Position> points=call.getArgument(0);
            assertThat(points).hasSize(5);
            assertThat(points.getFirst()).isEqualTo(points.getLast());
            assertThat(points.getFirst().name()).isEqualTo("Hotel");
            return candidate(points);
        });
        mvc.perform(post("/api/v1/trips/"+trip+"/itinerary/connect").header("Authorization","Bearer "+token)
            .contentType(MediaType.APPLICATION_JSON).content(payload(true)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.days[0].route.legs.length()").value(4));
    }

    @Test
    void emptyItineraryNeedsNoProviderAndCreatesNoSchedule() throws Exception {
        jdbc.update("DELETE FROM itinerary_items WHERE itinerary_id=?",itinerary);
        mvc.perform(post("/api/v1/trips/"+trip+"/itinerary/connect").header("Authorization","Bearer "+token)
            .contentType(MediaType.APPLICATION_JSON).content(payload(true)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.days").isEmpty());
        verifyNoInteractions(provider);
    }

    @Test
    void authenticationOwnershipValidationAndStaleRevisionFailBeforeProviderCalls() throws Exception {
        String body=payload(true); String path="/api/v1/trips/"+trip+"/itinerary/connect";
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isUnauthorized());
        for(var role:List.of(Role.GUEST,Role.USER)) {
            var other=account(role);
            mvc.perform(post(path).header("Authorization","Bearer "+jwt.generateAccessToken(new CustomUserDetails(other)))
                    .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(role==Role.GUEST?status().isForbidden():status().isNotFound());
        }
        mvc.perform(post(path).header("Authorization","Bearer "+token).contentType(MediaType.APPLICATION_JSON)
            .content(body.replace("\"expectedTripVersion\":0","\"expectedTripVersion\":1")))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TRIP_008"));
        mvc.perform(post(path).header("Authorization","Bearer "+token).contentType(MediaType.APPLICATION_JSON)
            .content(body.replace("\"DRIVE\"","\"INVALID\""))).andExpect(status().isBadRequest());
        verifyNoInteractions(provider);
    }

    @Test
    void editDuringProviderCallIsDetectedWithoutOverwritingIt() throws Exception {
        when(provider.route(anyList(),any(),anyString())).thenAnswer(call->{
            jdbc.update("UPDATE itineraries SET updated_at=updated_at+interval '1 second' WHERE id=?",itinerary);
            return candidate(call.getArgument(0));
        });
        mvc.perform(post("/api/v1/trips/"+trip+"/itinerary/connect").header("Authorization","Bearer "+token)
            .contentType(MediaType.APPLICATION_JSON).content(payload(false)))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TRIP_008"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM itinerary_items WHERE itinerary_id=?",Integer.class,itinerary)).isEqualTo(3);
    }

    @Test
    void excessiveOptimizationInputAndReadOnlyTripsRetainSavedOrder() throws Exception {
        for(int i=0;i<14;i++)addStop(date,16.03+i*0.001);
        var before=itineraries.get(owner.getId(),trip);
        mvc.perform(post("/api/v1/trips/"+trip+"/itinerary/connect").header("Authorization","Bearer "+token)
            .contentType(MediaType.APPLICATION_JSON).content(payload(true)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.days[0].optimization").value("LIMIT_EXCEEDED"));
        assertThat(itineraries.get(owner.getId(),trip)).isEqualTo(before);
        jdbc.update("UPDATE trips SET status='COMPLETED' WHERE id=?",trip);
        mvc.perform(post("/api/v1/trips/"+trip+"/itinerary/connect").header("Authorization","Bearer "+token)
            .contentType(MediaType.APPLICATION_JSON).content(payload(true)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.days[0].optimization").value("PRESERVED"));
    }
}
