package com.travel.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.travel.TestcontainersConfiguration;
import com.travel.auth.service.AuthTokenIssuer;
import com.travel.security.jwt.JwtUtils;
import com.travel.security.model.CustomUserDetails;
import com.travel.user.entity.User;
import com.travel.user.enums.Role;
import com.travel.user.repository.UserRepository;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class AuthorizationIntegrationTest {
    @Autowired
    WebApplicationContext context;

    @Autowired
    UserRepository users;

    @Autowired
    JwtUtils jwt;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    AuthTokenIssuer issuer;

    @Autowired
    PlatformTransactionManager transactions;

    MockMvc mvc;
    User member, admin, guest;
    String memberToken, adminToken, guestToken;
    ObjectMapper json = new ObjectMapper();

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        member = account(Role.USER);
        admin = account(Role.ADMIN);
        guest = account(Role.GUEST);
        memberToken = token(member);
        adminToken = token(admin);
        guestToken = token(guest);
    }

    User account(Role role) {
        return users.saveAndFlush(
            User.builder().email(UUID.randomUUID() + "@example.com").fullName("RBAC test").role(role).passwordHash("unused")
                .emailVerifiedAt(Instant.now()).build()
        );
    }

    String token(User user) {
        // Empty claims permissions intentionally prove that current database grants are authoritative.
        return jwt.generateAccessToken(new CustomUserDetails(user));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "/api/v1/trips",
            "/api/v1/home/dashboard",
            "/api/v1/journal/memories",
            "/api/v1/media/limits",
            "/api/v1/places/suggestions",
            "/api/v1/trips/00000000-0000-0000-0000-000000000001/planning/drafts/latest",
        }
    )
    void guestTokenCannotEnterMemberApis(String path) throws Exception {
        mvc.perform(get(path)).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("AUTH_001"));
        mvc.perform(get(path).header("Authorization", "Bearer " + guestToken)).andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("AUTH_002"));
    }

    @Test
    void journalAndMediaRequireOperationPermissionsForBothMemberRoles() throws Exception {
        String journal = "/api/v1/journal/memories";
        String media = "/api/v1/media";
        String id = UUID.randomUUID().toString();
        var file = new MockMultipartFile("file", "image.png", "image/png", new byte[] { 1 });
        var files = new MockMultipartFile("files", "image.png", "image/png", new byte[] { 1 });

        for (String role : List.of("USER", "ADMIN")) {
            var requests = List.of(
                get(journal),
                get(journal + "/detail").param("memoryId", id),
                post(journal).contentType(MediaType.APPLICATION_JSON).content("{}"),
                patch(journal + "/" + id).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"version\":0,\"note\":\"Updated\"}"),
                delete(journal).param("id", id),
                delete(journal + "/delete-memory").param("id", id),
                get(media + "/limits"),
                multipart(media + "/upload").file(file),
                multipart(media + "/uploads").file(files).param("tripId", id).param("memoryId", id),
                delete(media).param("id", id),
                delete(media + "/delete-media").param("id", id)
            );
            for (var request : requests) {
                mvc.perform(request.with(user("role-only").roles(role))).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("AUTH_002"));
            }
        }
    }

    @Test
    void journalAndMediaRejectUnknownPathsAndUnsupportedMethods() throws Exception {
        mvc.perform(get("/api/v1/journal/memories/unmapped").header("Authorization", "Bearer " + memberToken))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/media/unmapped").header("Authorization", "Bearer " + memberToken))
            .andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/media/limits").header("Authorization", "Bearer " + memberToken))
            .andExpect(status().isMethodNotAllowed()).andExpect(jsonPath("$.code").value("COMMON_007"));
    }

    @Test
    void migratedOperationsStillRequireTheirOwnPermissions() throws Exception {
        String trip = "/api/v1/trips/" + UUID.randomUUID();
        String dayRoute = trip + "/itinerary/days/2026-12-01/route";
        var readOnly = user("reader").authorities(
            new SimpleGrantedAuthority("ROLE_USER"),
            new SimpleGrantedAuthority("trip:read")
        );
        for (var request : List.of(
            get(trip + "/itinerary"),
            get(dayRoute),
            post(dayRoute + "/optimize"),
            delete(trip).param("version", "0"),
            delete(trip + "/places/" + UUID.randomUUID())
        )) {
            mvc.perform(request.with(readOnly)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_002"));
        }

        for (var request : List.of(
            get("/api/v1/admin/overview"),
            get("/api/v1/admin/knowledge"),
            get("/api/v1/admin/ai/executions"),
            get("/api/v1/admin/users"),
            get("/api/v1/admin/catalog"),
            multipart("/api/v1/admin/catalog/images/upload")
                .file(new MockMultipartFile("file", "image.png", "image/png", new byte[] { 1 }))
        )) {
            mvc.perform(request.with(user("role-only-admin").roles("ADMIN"))).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_002"));
        }
    }

    @Test
    void dashboardAndKnowledgeAreAdminOnlyAndReturnRealAggregates() throws Exception {
        mvc.perform(get("/api/v1/admin/overview")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/overview").header("Authorization", "Bearer " + memberToken)).andExpect(
            status().isForbidden()
        );
        mvc.perform(get("/api/v1/admin/overview").param("days", "7").header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.days").value(7))
            .andExpect(jsonPath("$.data.trend.length()").value(7));
        UUID province = province();
        UUID id = place(province, "INTERNAL", true, "EXISTENCE_ONLY");
        mvc.perform(get("/api/v1/admin/knowledge").header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.indexAvailable").value(false));
        mvc.perform(get("/api/v1/admin/knowledge").header("Authorization", "Bearer " + guestToken)).andExpect(
            status().isForbidden()
        );
        mvc.perform(
            get("/api/v1/admin/overview").param("days", "999").header("Authorization", "Bearer " + adminToken)
        ).andExpect(status().isBadRequest());
    }

    @Test
    void adminCatalogProvinceOptionsOnlyExposeOfficialCodes() throws Exception {
        UUID legacyId = province();
        String legacyCode = "R" + legacyId.toString().substring(0, 8);
        var result = mvc.perform(get("/api/v1/admin/catalog/provinces").header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk()).andReturn().getResponse();
        var options = json.readTree(result.getContentAsByteArray()).path("data");

        assertThat(options).anySatisfy(option -> assertThat(option.path("code").asText()).isEqualTo("48"));
        assertThat(options).noneSatisfy(option -> assertThat(option.path("code").asText()).isEqualTo(legacyCode));
        assertThat(options).allSatisfy(option -> assertThat(option.path("code").asText()).matches("[0-9]{2}"));
    }

    @Test
    void adminCanCreateCatalogPlaceOnlyForAnExistingProvinceCode() throws Exception {
        String payload = """
            {"name":"Catalog test %s","address":"Test address","latitude":16.06,"longitude":108.22,
             "provinceCode":"%s","placeType":"OUTDOOR","samplePhotoUrls":[],"description":"Test description",
             "tags":["HISTORY"],"estimatedDurationMinutes":30,"sourceUrl":"https://example.com",
             "reviewedOn":"2026-01-01","verificationScope":"EXISTENCE_ONLY",
             "coordinatesQuality":"UNKNOWN","hoursQuality":"UNKNOWN"}
            """;
        String nameSuffix = UUID.randomUUID().toString();
        mvc.perform(post("/api/v1/admin/catalog").header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(payload.formatted(nameSuffix, "00")))
            .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PLACE_002"));
        mvc.perform(post("/api/v1/admin/catalog").header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(payload.formatted(nameSuffix, "48")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.provinceCode").value("48"));
    }

    @Test
    void adminOverviewCountsUndeletedUsersAndGroupsUndeletedTripsByStatus() throws Exception {
        var request = get("/api/v1/admin/overview").param("days", "7").header("Authorization", "Bearer " + adminToken);
        var before = json.readTree(mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray())
            .path("data");
        var recentUser = account(Role.USER);
        var olderUser = account(Role.USER);
        jdbc.update("UPDATE users SET created_at=now()-interval '30 days' WHERE id=?", olderUser.getId());
        var deletedUser = account(Role.USER);
        jdbc.update("UPDATE users SET deleted_at=now() WHERE id=?", deletedUser.getId());
        jdbc.update("""
            INSERT INTO trips(user_id,name,status,created_at,deleted_at) VALUES
              (?,?, 'COMPLETED', now()-interval '10 minutes', NULL),
              (?,?, 'COMPLETED', now()-interval '30 days', NULL),
              (?,?, 'COMPLETED', now(), now())
            """, recentUser.getId(), "Recent trip", olderUser.getId(), "Older trip", deletedUser.getId(), "Deleted trip");
        long completedBefore = 0;
        for (var status : before.path("tripStatuses")) {
            if ("COMPLETED".equals(status.path("name").asText())) completedBefore = status.path("value").asLong();
        }

        var response = mvc.perform(request).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.users").value(before.path("users").asInt() + 2))
            .andExpect(jsonPath("$.data.newUsers").value(before.path("newUsers").asInt() + 1))
            .andExpect(jsonPath("$.data.trips").value(before.path("trips").asInt() + 2))
            .andExpect(jsonPath("$.data.newTrips").value(before.path("newTrips").asInt() + 1))
            .andReturn().getResponse();
        long expectedCompleted = completedBefore + 2;
        var statuses = json.readTree(response.getContentAsByteArray()).at("/data/tripStatuses");
        assertThat(statuses).anySatisfy(status -> {
            assertThat(status.path("name").asText()).isEqualTo("COMPLETED");
            assertThat(status.path("value").asLong()).isEqualTo(expectedCompleted);
        });
    }

    @Test
    void adminOverviewRanksPlacesAndProvincesAndCountsCheckIns() throws Exception {
        var request = get("/api/v1/admin/overview").param("days", "7").header("Authorization", "Bearer " + adminToken);
        var before = json.readTree(mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
        UUID firstProvince = province(), secondProvince = province();
        String provinceName = "Dashboard province " + firstProvince;
        jdbc.update("UPDATE provinces SET name=? WHERE id IN (?,?)", provinceName, firstProvince, secondProvince);
        UUID firstPlace = place(firstProvince, "INTERNAL", true, "EXISTENCE_ONLY");
        UUID sameNamePlace = place(firstProvince, "INTERNAL", true, "EXISTENCE_ONLY");
        UUID privatePlace = place(firstProvince, "USER", false, "EXISTENCE_ONLY");
        String placeName = "Dashboard place " + firstPlace, privateName = "Private place " + privatePlace;
        jdbc.update("UPDATE places SET name=? WHERE id IN (?,?)", placeName, firstPlace, sameNamePlace);
        jdbc.update("UPDATE places SET name=? WHERE id=?", privateName, privatePlace);
        UUID firstTrip = UUID.randomUUID(), secondTrip = UUID.randomUUID(), olderTrip = UUID.randomUUID(), deletedTrip = UUID.randomUUID();
        jdbc.update("""
            INSERT INTO trips(id, user_id, name, destination_province_id, created_at, deleted_at) VALUES
              (?, ?, 'First trip', ?, now()-interval '10 minutes', NULL),
              (?, ?, 'Second trip', ?, now()-interval '10 minutes', NULL),
              (?, ?, 'Another province', ?, now()-interval '10 minutes', NULL),
              (?, ?, 'Older trip', ?, now()-interval '30 days', NULL),
              (?, ?, 'Deleted trip', ?, now(), now())
            """, firstTrip, member.getId(), firstProvince, secondTrip, member.getId(), firstProvince,
            UUID.randomUUID(), member.getId(), secondProvince, olderTrip, member.getId(), firstProvince,
            deletedTrip, member.getId(), firstProvince);
        jdbc.update("""
            INSERT INTO trip_places(trip_id, place_id, visited) VALUES
              (?, ?, true), (?, ?, false), (?, ?, true), (?, ?, false), (?, ?, true), (?, ?, true)
            """, firstTrip, firstPlace, firstTrip, sameNamePlace, firstTrip, privatePlace,
            secondTrip, firstPlace, olderTrip, firstPlace, deletedTrip, firstPlace);

        var response = mvc.perform(request).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.checkIns").value(before.at("/data/checkIns").asInt() + 3))
            .andReturn().getResponse();
        var overview = json.readTree(response.getContentAsByteArray()).path("data");
        assertThat(overview.path("topPlaces")).anySatisfy(row -> {
            assertThat(row.path("name").asText()).isEqualTo(placeName);
            assertThat(row.path("value").asInt()).isEqualTo(2);
        }).noneSatisfy(row -> assertThat(row.path("name").asText()).isEqualTo(privateName));
        var provinceCounts = new ArrayList<Integer>();
        for (var row : overview.path("topProvinces")) {
            if (provinceName.equals(row.path("name").asText())) provinceCounts.add(row.path("value").asInt());
        }
        assertThat(provinceCounts).containsExactly(2, 1);
    }

    @Test
    void membersAndAdminsCanUseOwnWorkspaceButOnlyAdminCanListAccounts() throws Exception {
        for (String token : List.of(memberToken, adminToken))
            mvc.perform(get("/api/v1/trips").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/admin/users").header("Authorization", "Bearer " + memberToken)).andExpect(
            status().isForbidden()
        );
        mvc.perform(get("/api/v1/admin/users").header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.content[0].passwordHash").doesNotExist());
        mvc.perform(get("/api/v1/unknown-future-endpoint").header("Authorization", "Bearer " + adminToken)).andExpect(
            status().isForbidden()
        );
    }

    @Test
    void adminAccountSearchPaginatesLiteralMatchesAndOmitsDeletedAccounts() throws Exception {
        String keyword = "account-" + UUID.randomUUID();
        jdbc.update("UPDATE users SET full_name=?, created_at='2026-01-01' WHERE id IN (?,?)",
            keyword + "!%_\\", member.getId(), guest.getId());
        jdbc.update("UPDATE users SET full_name=? WHERE id=?", keyword + "!anything\\", admin.getId());
        User deleted = account(Role.USER);
        jdbc.update("UPDATE users SET full_name=?, deleted_at=now() WHERE id=?", keyword + "!%_\\", deleted.getId());
        var ordered = List.of(member.getId().toString(), guest.getId().toString()).stream().sorted().toList();
        String query = " " + keyword.toUpperCase(Locale.ROOT) + "!%_\\ ";

        for (int page = 0; page < ordered.size(); page++) {
            mvc.perform(get("/api/v1/admin/users").header("Authorization", "Bearer " + adminToken)
                .param("q", query).param("page", Integer.toString(page)).param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(page))
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(ordered.get(page)));
        }
        mvc.perform(get("/api/v1/admin/users").header("Authorization", "Bearer " + adminToken)
            .param("q", query).param("page", Integer.toString(Integer.MAX_VALUE)).param("size", "2"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.totalElements").value(2))
            .andExpect(jsonPath("$.data.content").isEmpty());
    }

    @Test
    void telemetryIsAdminOnlyAndExplicitlyDisabledWithoutMongo() throws Exception {
        mvc.perform(get("/api/v1/admin/ai/executions")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/ai/executions").header("Authorization", "Bearer " + memberToken)).andExpect(
            status().isForbidden()
        );
        mvc.perform(get("/api/v1/admin/ai/executions").header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("DISABLED"))
            .andExpect(jsonPath("$.data.data").doesNotExist());
    }

    @Test
    void adminSessionExposesCurrentCapabilitiesWithoutTokensOrPrivateCredentials() throws Exception {
        mvc.perform(get("/api/v1/admin/session")).andExpect(status().isUnauthorized());
        for (String token : List.of(memberToken, guestToken))
            mvc.perform(get("/api/v1/admin/session").header("Authorization", "Bearer " + token)).andExpect(
            status().isForbidden()
        );
        mvc.perform(get("/api/v1/admin/session").header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(admin.getId().toString()))
            .andExpect(jsonPath("$.data.permissions", org.hamcrest.Matchers.hasItem("admin:users")))
            .andExpect(jsonPath("$.data.accessToken").doesNotExist())
            .andExpect(jsonPath("$.data.passwordHash").doesNotExist());
    }

    @Test
    void publicReadsAndGuestSelfInspectionWorkButGuestCannotUpdateProfile() throws Exception {
        mvc.perform(get("/api/v1/destinations")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/health")).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.database").doesNotExist());
        mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + guestToken)).andExpect(status().isOk());
        mvc.perform(
            put("/api/v1/users/me").header("Authorization", "Bearer " + guestToken).contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"Changed\"}")
        ).andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "/api/v1/public/planning/generate-draft",
            "/api/v1/public/planning/retrieval/index",
            "/api/v1/public/planning/retrieval/intent",
            "/api/v1/public/planning/itinerary/optimize-and-audit",
            "/api/v1/public/planning/tsp/optimize",
            "/api/v1/public/planning/rules/evaluate",
        }
    )
    void publicNamedToolingRequiresAuthorization(String path) throws Exception {
        mvc.perform(post(path)).andExpect(status().isUnauthorized());
        mvc.perform(post(path).header("Authorization", "Bearer " + guestToken)).andExpect(status().isForbidden());
    }

    @Test
    void adminCannotReadAnotherPersonsTripOrItinerary() throws Exception {
        UUID trip = UUID.randomUUID();
        jdbc.update("INSERT INTO trips(id,user_id,name,destination,status) VALUES (?,?,?,'Da Nang','PLANNING')", trip,
            member.getId(), "Private");
        for (String suffix : List.of("", "/itinerary", "/weather"))
            mvc.perform(
            get("/api/v1/trips/" + trip + suffix).header("Authorization", "Bearer " + adminToken)
        ).andExpect(status().isNotFound());
    }

    @Test
    void lockingInvalidatesAccessAndRefreshAndUnlockingDoesNotReviveOldTokens() throws Exception {
        var auth = new TransactionTemplate(transactions).execute(s ->
            issuer.issue(users.findById(member.getId()).orElseThrow())
        );
        change(member, Role.USER, true, 0, adminToken).andExpect(status().isOk());
        mvc.perform(get("/api/v1/trips").header("Authorization", "Bearer " + auth.getAccessToken())).andExpect(
            status().isUnauthorized()
        );
        mvc.perform(
            post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("refreshToken", auth.getRefreshToken())))
        ).andExpect(status().isForbidden());
        change(member, Role.USER, false, 1, adminToken).andExpect(status().isOk());
        mvc.perform(get("/api/v1/trips").header("Authorization", "Bearer " + auth.getAccessToken())).andExpect(
            status().isUnauthorized()
        );
        assertThat(
            jdbc.queryForObject("SELECT count(*) FROM admin_account_events WHERE target_id=?", Integer.class, member.getId())
        ).isEqualTo(2);
        assertThat(
            jdbc.queryForObject("SELECT count(*) FROM auth_refresh_tokens WHERE user_id=?", Integer.class, member.getId())
        ).isZero();
        mvc.perform(get("/api/v1/admin/users/events").header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.content[0].actorEmail").value(admin.getEmail()))
            .andExpect(jsonPath("$.data.content[0].targetEmail").value(member.getEmail()));
    }

    @Test
    void roleChangeRevokesOldAdminTokenAndStaleUpdatesConflict() throws Exception {
        var other = account(Role.ADMIN);
        String old = token(other);
        change(other, Role.USER, false, 0, adminToken).andExpect(status().isOk());
        mvc.perform(get("/api/v1/admin/users").header("Authorization", "Bearer " + old)).andExpect(
            status().isUnauthorized()
        );
        change(other, Role.GUEST, false, 0, adminToken).andExpect(status().isConflict());
        mvc.perform(
            get("/api/v1/admin/users").header(
                "Authorization",
                "Bearer " + token(users.findById(other.getId()).orElseThrow())
            )
        ).andExpect(status().isForbidden());
    }

    @Test
    void selfLockAndSelfDemotionAreRejectedWithoutAuditOrVersionChange() throws Exception {
        change(admin, Role.USER, false, 0, adminToken).andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("ADMIN_002"));
        change(admin, Role.ADMIN, true, 0, adminToken).andExpect(status().isConflict());
        assertThat(users.findById(admin.getId()).orElseThrow().getSessionVersion()).isZero();
    }

    @Test
    void currentPermissionsOverridePermissionsInAnExistingToken() throws Exception {
        jdbc.update(
            "DELETE FROM role_permissions WHERE role='USER' AND permission_id=(SELECT id FROM permissions WHERE name='trip:read')"
        );

        try {
            mvc.perform(get("/api/v1/trips").header("Authorization", "Bearer " + memberToken)).andExpect(
                status().isForbidden()
            );
        } finally {
            jdbc.update(
                "INSERT INTO role_permissions(role,permission_id) SELECT 'USER',id FROM permissions WHERE name='trip:read' ON CONFLICT DO NOTHING"
            );
        }
    }

    @Test
    void concurrentCrossDemotionsCannotRemoveAllAdministrators() throws Exception {
        // Each can demote the other; serialization rechecks the actor after the winner commits.
        var other = account(Role.ADMIN);
        String otherToken = token(other);
        var start = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);

        try {
            var a = pool.submit(() -> {
                start.await();
                return change(other, Role.USER, false, 0, adminToken).andReturn().getResponse().getStatus();
            });
            var b = pool.submit(() -> {
                start.await();
                return change(admin, Role.USER, false, 0, otherToken).andReturn().getResponse().getStatus();
            });
            start.countDown();
            var statuses = List.of(a.get(15, TimeUnit.SECONDS), b.get(15, TimeUnit.SECONDS));
            assertThat(statuses).contains(200);
            assertThat(statuses.stream().filter(s -> s == 200).count()).isEqualTo(1);
            assertThat(
                jdbc.queryForObject("SELECT count(*) FROM users WHERE id IN (?,?) AND role='ADMIN' AND locked_at IS NULL",
                    Integer.class, admin.getId(), other.getId())
            ).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }

    ResultActions change(User target, Role role, boolean locked, long version, String actorToken) throws Exception {
        return mvc.perform(
            patch("/api/v1/admin/users/" + target.getId()).header("Authorization", "Bearer " + actorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("role", role, "locked", locked, "version", version)))
        );
    }

    @Test
    void publicCatalogNeverExposesPrivateUnapprovedOrUnverifiedDemoPlaces() throws Exception {
        UUID province = province();
        UUID published = place(province, "INTERNAL", true, "EXISTENCE_ONLY");
        UUID privatePlace = place(province, "USER", true, "EXISTENCE_ONLY");
        UUID unapproved = place(province, "INTERNAL", false, "EXISTENCE_ONLY");
        UUID demo = place(province, "INTERNAL", true, "EXISTENCE_ONLY");
        jdbc.update("UPDATE place_retrieval_profiles SET archived_at=now() WHERE place_id=?", demo);
        mvc.perform(get("/api/v1/public/places/" + published)).andExpect(status().isOk());
        for (UUID id : List.of(privatePlace, unapproved, demo))
            mvc.perform(get("/api/v1/public/places/" + id)).andExpect(status().isNotFound());
        var response = mvc
            .perform(get("/api/v1/public/places").param("provinceId", province.toString()).param("q", "RBAC catalog"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(json.readTree(response).path("data").path("content")).hasSize(1);
    }

    @Test
    void catalogApprovalRequiresAdminAndRejectsStaleOrExplicitlyUnverifiedData() throws Exception {
        UUID province = province();
        UUID id = place(province, "INTERNAL", false, "EXISTENCE_ONLY");
        mvc.perform(
            patch("/api/v1/admin/catalog/" + id).header("Authorization", "Bearer " + memberToken)
                .contentType(MediaType.APPLICATION_JSON).content("{\"approved\":true,\"version\":1}")
        ).andExpect(status().isForbidden());
        mvc.perform(
            patch("/api/v1/admin/catalog/" + id).header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON).content("{\"approved\":true,\"version\":1}")
        ).andExpect(status().isOk());
        mvc.perform(get("/api/v1/public/places/" + id)).andExpect(status().isOk());
        mvc.perform(
            patch("/api/v1/admin/catalog/" + id).header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON).content("{\"approved\":false,\"version\":1}")
        ).andExpect(status().isConflict());
        UUID demo = place(province, "INTERNAL", false, "EXISTENCE_ONLY");
        jdbc.update("UPDATE place_retrieval_profiles SET archived_at=now() WHERE place_id=?", demo);
        mvc.perform(
            patch("/api/v1/admin/catalog/" + demo).header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON).content("{\"approved\":true,\"version\":1}")
        ).andExpect(status().isNotFound());
        assertThat(
            jdbc.queryForObject("SELECT count(*) FROM admin_catalog_events WHERE place_id=?", Integer.class, id)
        ).isEqualTo(1);
    }

    UUID province() {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO provinces(id,code,name) VALUES (?,?,?)", id, "R" + id.toString().substring(0, 8),
            "RBAC fixture province");
        return id;
    }

    UUID place(UUID province, String source, boolean approved, String scope) {
        UUID id = UUID.randomUUID();
        jdbc.update(
            "INSERT INTO places(id,name,latitude,longitude,province_id,source,owner_id,place_type) VALUES (?,'RBAC catalog fixture',16.06,108.22,?,?,?,'OUTDOOR')",
            id,
            province,
            source,
            source.equals("USER") ? member.getId() : null
        );
        jdbc.update(
            "INSERT INTO place_retrieval_profiles(place_id,description,tags,estimated_duration_minutes,source_url,reviewed_on,verification_scope,approved) VALUES (?,'Fixture',ARRAY['HISTORY'],30,'https://example.com',CURRENT_DATE,?,?)",
            id,
            scope,
            approved
        );
        return id;
    }
}
