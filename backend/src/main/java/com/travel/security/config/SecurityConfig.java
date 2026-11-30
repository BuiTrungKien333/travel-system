package com.travel.security.config;

import com.travel.security.filter.ApiUsageLimitFilter;
import com.travel.security.filter.JwtAuthenticationFilter;
import com.travel.security.jwt.ApiAccessDeniedHandler;
import com.travel.security.jwt.JwtAuthenticationEntryPoint;
import jakarta.servlet.DispatcherType;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.expression.WebExpressionAuthorizationManager;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final ApiUsageLimitFilter apiUsageLimitFilter;
    private final JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;
    private final ApiAccessDeniedHandler accessDeniedHandler;
    private final Environment environment;

    private static final String[] PUBLIC_POST_ENDPOINTS = {
            "/api/v1/auth/register",
            "/api/v1/auth/login",
            "/api/v1/auth/refresh",
            "/api/v1/auth/logout",
            "/api/v1/auth/resend-verification",
            "/api/v1/auth/verify-email",
            "/api/v1/auth/forgot-password",
            "/api/v1/auth/reset-password",
            "/api/v1/auth/google/challenge",
            "/api/v1/auth/google",
            "/api/v1/auth/google/verify-link"
    };

    private static final String[] PUBLIC_GET_ENDPOINTS = {
            "/api/v1/health",
            "/actuator/health",
            "/actuator/health/liveness",
            "/actuator/health/readiness",
            "/api/v1/destinations",
            "/api/v1/public/places",
            "/api/v1/public/places/*",
            "/api/v1/public/weather/current",
            "/api/v1/public/weather/forecast",
            "/api/v1/auth/verify-email",
            "/api/v1/auth/google/verify-link"
    };

    private static final String[] SWAGGER_ENDPOINTS = {
            "/v3/api-docs/**",
            "/swagger-ui/**",
            "/swagger-ui.html"
    };

    @Value("${application.security.cors.allowed-origins:http://localhost:3000,http://localhost:5173}")
    private String[] allowedOrigins;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(jwtAuthenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler)
                )
                .authorizeHttpRequests(auth -> auth
                        // 1. Public & Error endpoints
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.POST, PUBLIC_POST_ENDPOINTS).permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_GET_ENDPOINTS).permitAll()

                        // 2. Swagger / OpenAPI (Mở cho dev/test/rag-demo, khóa ở prod)
                        .requestMatchers(SWAGGER_ENDPOINTS).access(swaggerAuthorization())

                        // 3. Admin & System endpoints
                        .requestMatchers("/actuator/**").access(admin("admin:system:read"))
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/admin/ai/executions",
                                "/api/v1/admin/overview",
                                "/api/v1/admin/integrations/health"
                        ).access(admin("admin:system:read"))
                        .requestMatchers(HttpMethod.POST, "/api/v1/admin/integrations/health/check")
                        .access(admin("admin:system:read"))
                        .requestMatchers(HttpMethod.GET, "/api/v1/admin/knowledge").access(admin("admin:catalog"))
                        .requestMatchers(HttpMethod.GET, "/api/v1/admin/session").hasRole("ADMIN")
                        .requestMatchers("/api/v1/admin/users/**").access(admin("admin:users"))
                        .requestMatchers("/api/v1/admin/catalog/**").access(admin("admin:catalog"))
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/admin/planning/retrieval/index",
                                "/api/v1/admin/planning/retrieval/search",
                                "/api/v1/public/planning/retrieval/index"
                        ).access(admin("admin:ai:index"))
                        .requestMatchers("/api/v1/admin/**").denyAll()

                        // 4. User Profile & Dashboard
                        .requestMatchers(HttpMethod.GET, "/api/v1/users/me").authenticated()
                        .requestMatchers(HttpMethod.PUT, "/api/v1/users/me").access(member("profile:update"))
                        .requestMatchers(HttpMethod.GET, "/api/v1/home/dashboard").access(member("trip:read"))

                        // 5. Trips & Itinerary
                        .requestMatchers("/api/v1/trips/*/planning/drafts/**").access(member("planning:generate"))
                        .requestMatchers("/api/v1/trips/*/itinerary/**").access(member("itinerary:manage"))
                        .requestMatchers(HttpMethod.GET, "/api/v1/trips", "/api/v1/trips/**").access(member("trip:read"))
                        .requestMatchers(HttpMethod.POST, "/api/v1/trips").access(member("trip:create"))
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/trips/*").access(member("trip:delete"))
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/trips/*/places/*").access(member("trip:update"))
                        .requestMatchers(HttpMethod.POST, "/api/v1/trips/**").access(member("trip:update"))
                        .requestMatchers(HttpMethod.PUT, "/api/v1/trips/**").access(member("trip:update"))
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/trips/**").access(member("trip:update"))

                        // 6. Journal & Media
                        .requestMatchers(HttpMethod.GET, "/api/v1/journal/memories/**").access(member("memory:read"))
                        .requestMatchers(HttpMethod.POST, "/api/v1/journal/memories").access(member("memory:create"))
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/journal/memories/*").access(member("memory:update"))
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/journal/memories", "/api/v1/journal/memories/delete-memory")
                        .access(member("memory:delete"))
                        .requestMatchers(HttpMethod.GET, "/api/v1/media/limits").access(member("media:upload"))
                        .requestMatchers(HttpMethod.POST, "/api/v1/media/upload", "/api/v1/media/uploads")
                        .access(member("media:upload"))
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/media", "/api/v1/media/delete-media")
                        .access(member("media:delete"))

                        // 7. Maps, Places & AI Planning
                        .requestMatchers(HttpMethod.GET, "/api/v1/places/search", "/api/v1/places/addresses")
                        .access(member("maps:use"))
                        .requestMatchers(HttpMethod.POST, "/api/v1/routes", "/api/v1/navigation/routes")
                        .access(member("maps:use"))
                        .requestMatchers(HttpMethod.GET, "/api/v1/places/*").access(member("place:read"))
                        .requestMatchers("/api/v1/planning/**", "/api/v1/public/planning/**")
                        .access(member("planning:generate"))

                        // 8. Chặn tất cả các route không khai báo (Fail-closed)
                        .anyRequest().denyAll()
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(apiUsageLimitFilter, AuthorizationFilter.class);

        return http.build();
    }

    private WebExpressionAuthorizationManager swaggerAuthorization() {
        boolean isDevProfile = environment.acceptsProfiles(Profiles.of("dev", "test", "rag-demo"));
        String expression = isDevProfile ? "permitAll" : "hasRole('ADMIN') and hasAuthority('admin:system:read')";
        return new WebExpressionAuthorizationManager(expression);
    }

    private static WebExpressionAuthorizationManager member(String permission) {
        return new WebExpressionAuthorizationManager("hasAnyRole('USER','ADMIN') and hasAuthority('" + permission + "')");
    }

    private static WebExpressionAuthorizationManager admin(String permission) {
        return new WebExpressionAuthorizationManager("hasRole('ADMIN') and hasAuthority('" + permission + "')");
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of(allowedOrigins));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept-Language", "X-Request-ID"));
        config.setExposedHeaders(List.of("X-Request-ID", "X-Rate-Limit-Remaining"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}