package com.pardur.controller;

import com.pardur.dto.request.CreateEpochRequest;
import com.pardur.dto.request.UpdateEpochRequest;
import com.pardur.dto.response.EpochDto;
import com.pardur.service.TimelineService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST endpoints for timeline epoch management.
 * Mapped under /api/worlds/{worldId}/epochs.
 */
@RestController
@RequestMapping("/api/worlds/{worldId}/epochs")
public class TimelineEpochController {

    private final TimelineService timelineService;

    public TimelineEpochController(TimelineService timelineService) {
        this.timelineService = timelineService;
    }

    /**
     * Returns all epochs for a world, ordered by start position.
     *
     * @param worldId target world
     * @return list of epoch DTOs
     */
    @GetMapping
    public ResponseEntity<List<EpochDto>> getEpochs(@PathVariable Integer worldId, Authentication auth) {
        return ResponseEntity.ok(timelineService.getEpochs(worldId, auth));
    }

    /**
     * Creates a new epoch.
     *
     * @param worldId target world
     * @param req     validated request body
     * @param auth    authenticated principal
     * @return the created epoch with HTTP 201
     */
    @PostMapping
    public ResponseEntity<EpochDto> createEpoch(
            @PathVariable Integer worldId,
            @Valid @RequestBody CreateEpochRequest req,
            Authentication auth) {
        EpochDto created = timelineService.createEpoch(worldId, req, auth);
        return ResponseEntity.status(201).body(created);
    }

    /**
     * Updates an existing epoch's label, colour, and boundaries.
     *
     * @param worldId target world
     * @param epochId epoch to update
     * @param req     validated request body
     * @return the updated epoch
     */
    @PutMapping("/{epochId}")
    public ResponseEntity<EpochDto> updateEpoch(
            @PathVariable Integer worldId,
            @PathVariable Integer epochId,
            @Valid @RequestBody UpdateEpochRequest req, Authentication auth) {
        return ResponseEntity.ok(timelineService.updateEpoch(worldId, epochId, req, auth));
    }

    /**
     * Deletes an epoch. Events are not affected.
     *
     * @param worldId target world
     * @param epochId epoch to delete
     * @return HTTP 204
     */
    @DeleteMapping("/{epochId}")
    public ResponseEntity<Void> deleteEpoch(
            @PathVariable Integer worldId,
            @PathVariable Integer epochId, Authentication auth) {
        timelineService.deleteEpoch(worldId, epochId, auth);
        return ResponseEntity.noContent().build();
    }
}
