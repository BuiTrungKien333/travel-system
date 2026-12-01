package com.travel.memory.controller;

import com.travel.common.exception.AppException;
import com.travel.common.exception.ErrorCode;
import com.travel.common.response.ApiResponse;
import com.travel.memory.dto.request.CreateMemoryRequest;
import com.travel.memory.dto.request.UpdateMemoryRequest;
import com.travel.memory.dto.response.MemoryResponse;
import com.travel.memory.service.MemoryService;
import com.travel.security.util.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/journal/memories")
@RequiredArgsConstructor
@Slf4j(topic = "MEMORY_CONTROLLER")
@Tag(name = "Memories")
@SecurityRequirement(name = "bearerAuth")
public class MemoryController {
    private final MemoryService memoryService;

    @PatchMapping("/{id}")
    @PreAuthorize("hasAuthority('memory:update')")
    @Operation(summary = "Update memory note",
        description = "Owner only. Updates the note of an existing memory using optimistic version checking.")
    public ApiResponse<MemoryResponse> updateNote(
        @PathVariable UUID id,
        @Valid @RequestBody UpdateMemoryRequest request
    ) {
        return ApiResponse.success(memoryService.updateNote(id, SecurityUtils.getCurrentUserId(), request));
    }

    /**
     * Create metadata; attach image files through the media endpoint.
     * POST /api/v1/journal/memories
     */
    @PostMapping
    @PreAuthorize("hasAuthority('memory:create')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
        summary = "Create new memory",
        description = "Creates memory metadata. Reuse clientRequestId for safe retries; attach validated files through the media endpoint."
    )
    public ApiResponse<MemoryResponse> createMemory(@Valid @RequestBody CreateMemoryRequest request) {
        UUID currentUserId = SecurityUtils.getCurrentUserId();
        log.info("User [{}] is creating memory for trip [{}]", currentUserId, request.getTripId());

        MemoryResponse response = memoryService.createMemory(currentUserId, request);
        return ApiResponse.success("Memory created successfully", response);
    }

    /**
     * Retrieve detailed memory information by ID via query parameter.
     * GET /api/v1/journal/memories/detail?id=...
     */
    @GetMapping("/detail")
    @PreAuthorize("hasAuthority('memory:read')")
    @Operation(summary = "Get memory details",
        description = "Retrieves detailed information of a specific memory by its ID query parameter")
    public ApiResponse<MemoryResponse> getMemoryById(@RequestParam("memoryId") UUID id) {
        UUID currentUserId = SecurityUtils.getCurrentUserId();
        MemoryResponse response = memoryService.getMemoryById(id, currentUserId);
        return ApiResponse.success(response);
    }

    /**
     * Retrieve paginated list of memories for the authenticated user.
     * Optionally filter by trip: GET /api/v1/journal/memories?tripId=...
     */
    @GetMapping
    @PreAuthorize("hasAuthority('memory:read')")
    @Operation(summary = "List memories",
        description = "Retrieves a paginated list of memories for the authenticated user, optionally filtered by tripId")
    public ApiResponse<Page<MemoryResponse>> getMemories(
        @RequestParam(value = "tripId", required = false) UUID tripId,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
        @ParameterObject @PageableDefault(size = 20, sort = "experiencedAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        UUID currentUserId = SecurityUtils.getCurrentUserId();
        if (date != null) {
            if (tripId == null) throw new AppException(ErrorCode.VALIDATION_ERROR);
            return ApiResponse.success(memoryService.getMemoriesByTripDay(tripId, currentUserId, date, pageable));
        }

        Page<MemoryResponse> responses;
        if (tripId != null) {
            responses = memoryService.getMemoriesByTrip(tripId, currentUserId, pageable);
        } else {
            responses = memoryService.getMemoriesByUser(currentUserId, pageable);
        }

        return ApiResponse.success(responses);
    }

    /**
     * Soft delete a memory (and all its associated media items).
     * DELETE /api/v1/journal/memories?id=... (alias: /delete-memory)
     */
    @DeleteMapping(value = { "", "/delete-memory" })
    @PreAuthorize("hasAuthority('memory:delete')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete memory",
        description = "Archives an owned memory immediately. Its stored images are cleaned up asynchronously with retries.")
    public void deleteMemory(@RequestParam("id") UUID id) {
        UUID currentUserId = SecurityUtils.getCurrentUserId();
        log.info("User [{}] is deleting memory [{}]", currentUserId, id);
        memoryService.deleteMemory(id, currentUserId);
    }
}
