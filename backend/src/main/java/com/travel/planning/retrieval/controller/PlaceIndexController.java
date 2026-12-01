package com.travel.planning.retrieval.controller;

import com.travel.common.response.ApiResponse;
import com.travel.planning.retrieval.dto.response.PlaceIndexResponse;
import com.travel.planning.retrieval.service.PlaceRetrievalService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile({ "dev", "rag-demo" })
@RequestMapping("/api/v1/public/planning/retrieval")
@Tag(name = "Planning - Retrieval & Intent")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasAuthority('admin:ai:index')")
public class PlaceIndexController {
    private final PlaceRetrievalService service;

    public PlaceIndexController(PlaceRetrievalService service) {
        this.service = service;
    }

    @PostMapping("/index")
    @Operation(summary = "Index approved places for RAG (dev/rag-demo alias)",
        description = "Admin only (admin:ai:index) in dev/rag-demo profiles. Re-indexes approved places into vector storage.")
    public ApiResponse<PlaceIndexResponse> index() {
        return ApiResponse.success(service.index());
    }
}
