package com.travel.planning.retrieval.controller;

import com.travel.common.response.ApiResponse;
import com.travel.planning.retrieval.dto.response.PlaceSearchResponse;
import com.travel.planning.retrieval.model.PlaceCandidate;
import com.travel.planning.retrieval.service.PlaceRetrievalService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.util.List;

import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile({"dev", "rag-demo"})
@RequestMapping("/api/v1/public/planning/retrieval")
@Tag(name = "Planning - Retrieval & Intent")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasAuthority('planning:generate')")
public class PlaceRetrievalController {
    private final PlaceRetrievalService service;

    public PlaceRetrievalController(PlaceRetrievalService service) {
        this.service = service;
    }

    @GetMapping("/catalog")
    @Operation(summary = "List curated RAG place catalog",
            description = "Available in dev/rag-demo profiles (requires planning:generate). Returns approved candidate places in the retrieval catalog.")
    public ApiResponse<List<PlaceCandidate>> catalog() {
        return ApiResponse.success(service.catalog());
    }

    @PostMapping("/search")
    @Operation(
            summary = "Retrieve eligible place candidates for a province",
            description = "Available in dev/rag-demo profiles (requires planning:generate). Matches positiveQuery with optional excludedTags and provinceCode filter; does not build an itinerary."
    )
    public ApiResponse<PlaceSearchResponse> search(@Valid @RequestBody SearchRequest request) {
        return ApiResponse.success(
                service.search(request.positiveQuery(), request.excludedTags(), request.provinceCode(), request.limit())
        );
    }

    public record SearchRequest(
            @NotBlank @Size(max = 1000) String positiveQuery,
            @Size(max = 10) List<@Pattern(regexp = "[A-Z_]{2,30}") String> excludedTags,
            @Pattern(regexp = "\\d{2}") String provinceCode,
            @Min(1) @Max(8) int limit
    ) {
        public SearchRequest {
            excludedTags = excludedTags == null ? List.of() : List.copyOf(excludedTags);
        }
    }
}
