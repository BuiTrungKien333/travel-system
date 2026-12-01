package com.travel.maps.service;

import com.travel.common.exception.AppException;
import com.travel.common.exception.ErrorCode;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NavigationBudget {
    public record Reservation(long id, int credits, int legs) {
    }

    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final boolean enabled, freePlanConfirmed;
    private final int limit, creditsPerCall;

    public NavigationBudget(JdbcTemplate jdbc, Clock clock,
                            @Value("${application.maps.navigation.enabled:false}") boolean enabled,
                            @Value("${application.maps.navigation.free-plan-confirmed:false}") boolean freePlanConfirmed,
                            @Value("${application.maps.navigation.credit-limit:768}") int limit,
                            @Value("${application.maps.navigation.credits-per-call:64}") int creditsPerCall) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.enabled = enabled;
        this.freePlanConfirmed = freePlanConfirmed;
        this.limit = limit;
        this.creditsPerCall = creditsPerCall;
    }

    @Transactional
    public Reservation reserveRoutes(int legs) {
        if (!enabled || !freePlanConfirmed || legs < 1 || legs > 24 || limit < 1 || limit > 2500
                || creditsPerCall < 2 * legs + 10) {
            throw new AppException(ErrorCode.NAVIGATION_UNAVAILABLE);
        }

        // Serialize reservations across application instances; provider failures are not refunded.
        jdbc.execute("SELECT pg_advisory_xact_lock(72419023)");
        var cutoff = OffsetDateTime.ofInstant(clock.instant().minus(Duration.ofHours(24)), ZoneOffset.UTC);
        long used = jdbc.queryForObject(
                "SELECT coalesce(sum(credits),0) FROM navigation_provider_usage WHERE provider IN ('geoapify-navigation','geoapify-routing') AND charged_at>?",
                Long.class, cutoff);
        int reserved = (2 * legs + 10) * 2;
        if (used + reserved > limit) throw new AppException(ErrorCode.NAVIGATION_QUOTA_EXHAUSTED);
        Long id = jdbc.queryForObject("INSERT INTO navigation_provider_usage(provider,credits,charged_at) VALUES (?,?,?) RETURNING id",
                Long.class, "geoapify-navigation", reserved, OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC));
        if (id == null) throw new IllegalStateException("Missing navigation reservation");
        return new Reservation(id, reserved, legs);
    }

    @Transactional
    public void settleRoutes(Reservation reservation, double balancedDistance, double shortDistance) {
        if (!Double.isFinite(balancedDistance) || !Double.isFinite(shortDistance)
                || balancedDistance < 0 || shortDistance < 0 || balancedDistance > 5000000 || shortDistance > 5000000)
            throw new AppException(ErrorCode.PLACE_PROVIDER_INVALID_RESPONSE);

        // Each candidate costs one baseline + one route_details credit per leg, plus distance.
        int charged = 4 * reservation.legs() + (int) (balancedDistance / 500000) + (int) (shortDistance / 500000);
        if (charged > reservation.credits()) throw new AppException(ErrorCode.NAVIGATION_UNAVAILABLE);
        jdbc.update("UPDATE navigation_provider_usage SET credits=? WHERE id=? AND provider='geoapify-navigation' AND credits=?",
                charged, reservation.id(), reservation.credits());
    }
}
