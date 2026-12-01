package com.travel.planning.draft.controller;

import com.travel.common.response.ApiResponse;
import com.travel.planning.draft.dto.request.GenerateDraftRequest;
import com.travel.planning.draft.dto.response.DraftResponse;
import com.travel.planning.draft.service.DraftService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile({ "dev", "rag-demo" })
@RequestMapping("/api/v1/public/planning")
@Tag(name = "Planning - Drafts")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasAuthority('planning:generate')")
public class DraftController {
    private final DraftService service;

    public DraftController(DraftService service) {
        this.service = service;
    }

    @PostMapping("/generate-draft")
    @Operation(
        summary = "Preview a 1–3 day itinerary draft without persistence",
        description = "Available in dev/rag-demo profiles (requires planning:generate). Generates a draft from text or structured preferences with AI/fallback provenance."
    )
    public ApiResponse<DraftResponse> generate(@Valid @RequestBody GenerateDraftRequest request) {
        return ApiResponse.success(service.generate(request));
    }
}
