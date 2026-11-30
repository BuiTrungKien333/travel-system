package com.travel.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import io.swagger.v3.oas.models.tags.Tag;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    public static final String BEARER_AUTH = "bearerAuth";

    @Bean
    public OpenAPI openAPI(@Value("${app.openapi.dev-url:http://localhost:18081}") String devUrl) {
        return new OpenAPI()
            .info(
                new Info()
                    .title("Travel System Core API")
                    .version("1.0.0")
                    .description("REST API specification for Travel System (Auth, Trips, Itineraries, Places, Maps, Weather, Memories, Media, AI Planning, and Admin).")
                    .license(new License().name("Apache 2.0").url("https://www.apache.org/licenses/LICENSE-2.0"))
                    .contact(new Contact().name("Bui Trung Kien").email("buitrungkien2005qng@gmail.com"))
            )
            .servers(List.of(new Server().url(devUrl).description("Development Server")))
            .tags(
                List.of(
                    tag("Admin - Catalog", "Administrative place catalog management and media uploads"),
                    tag("Admin - Overview & Health", "Administrative overview metrics, integration health probes, and AI execution telemetry"),
                    tag("Admin - Users & Sessions", "Administrative user account management and admin session inspection"),
                    tag("Authentication", "User registration, email/password login, token refresh, email verification, password reset, and Google sign-in"),
                    tag("Destinations", "Public destination catalog browsing"),
                    tag("Health", "Public service availability probe"),
                    tag("Home", "Personalized authenticated home dashboard"),
                    tag("Itineraries", "Multi-day trip itinerary management, day schedules, route previews, and optimization apply"),
                    tag("Maps & Navigation", "Place search, routing, and turn-by-turn trip navigation"),
                    tag("Media", "Media upload limits, Cloudinary image uploads, and media deletion"),
                    tag("Memories", "Personal travel memories and journal management"),
                    tag("Places", "Public and authenticated place discovery, details, and address autocomplete"),
                    tag("Planning - Drafts", "AI/fallback itinerary draft generation and trip draft management"),
                    tag("Planning - Optimization & Rules", "Held-Karp TSP optimization, deterministic rule evaluation, and AI Copilot audit"),
                    tag("Planning - Retrieval & Intent", "Vietnamese travel intent extraction and hybrid RAG place retrieval/indexing"),
                    tag("Trips", "Private trip CRUD, completion, and trip-place membership"),
                    tag("Users", "Authenticated user profile retrieval and updates"),
                    tag("Weather", "Public weather forecasts and trip-context weather advisory")
                )
            )
            .components(new Components().addSecuritySchemes(BEARER_AUTH, createBearerScheme()));
    }

    private Tag tag(String name, String description) {
        return new Tag().name(name).description(description);
    }

    private SecurityScheme createBearerScheme() {
        return new SecurityScheme()
            .type(SecurityScheme.Type.HTTP)
            .scheme("bearer")
            .bearerFormat("JWT")
            .description("JWT access token in the Authorization header: Bearer <token>");
    }
}
