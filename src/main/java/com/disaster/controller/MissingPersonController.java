package com.disaster.controller;

import com.disaster.dto.*;
import com.disaster.models.MissingPerson;
import com.disaster.models.Role;
import com.disaster.models.User;
import com.disaster.service.MissingPersonService;
import com.disaster.service.TokenAuthService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Missing-person registry. Browsing is public; reporting, sightings and claims need
 * a signed-in account. Staff tools need ADMIN or RESPONSE_TEAM.
 */
@RestController
@RequestMapping("/api/missing-persons")
public class MissingPersonController {

    private final MissingPersonService missingPersonService;
    private final TokenAuthService tokenAuthService;

    @Autowired
    public MissingPersonController(MissingPersonService missingPersonService,
                                   TokenAuthService tokenAuthService) {
        this.missingPersonService = missingPersonService;
        this.tokenAuthService = tokenAuthService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<MissingPersonResponse>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String q) {
        return ResponseEntity.ok(missingPersonService.publicPage(page, size, status, q));
    }

    @GetMapping("/{id}")
    public ResponseEntity<MissingPersonResponse> get(@PathVariable String id) {
        return ResponseEntity.ok(MissingPersonResponse.from(missingPersonService.get(id), false));
    }

    @PostMapping
    public ResponseEntity<MissingPersonResponse> report(
            @Valid @RequestBody MissingPersonRequest req,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        User user = tokenAuthService.requireUser(authHeader);
        MissingPerson saved = missingPersonService.create(user, req);
        return new ResponseEntity<>(MissingPersonResponse.from(saved, true), HttpStatus.CREATED);
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<MissingPersonResponse> updateStatus(
            @PathVariable String id,
            @RequestBody Map<String, String> body,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        User actor = tokenAuthService.requireUser(authHeader);
        MissingPerson saved = missingPersonService.updateStatus(id, body.get("status"), body.get("note"), actor);
        return ResponseEntity.ok(MissingPersonResponse.from(saved, true));
    }

    @GetMapping("/{id}/sightings")
    public ResponseEntity<List<SightingResponse>> sightings(@PathVariable String id) {
        return ResponseEntity.ok(missingPersonService.publicSightings(id));
    }

    @PostMapping("/{id}/sightings")
    public ResponseEntity<SightingResponse> addSighting(
            @PathVariable String id,
            @Valid @RequestBody SightingRequest req,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        User user = tokenAuthService.requireUser(authHeader);
        return new ResponseEntity<>(
                SightingResponse.from(missingPersonService.addSighting(id, user, req), true),
                HttpStatus.CREATED);
    }

    @PostMapping("/{id}/claims")
    public ResponseEntity<ClaimResponse> claim(
            @PathVariable String id,
            @Valid @RequestBody ClaimRequest req,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        User user = tokenAuthService.requireUser(authHeader);
        return new ResponseEntity<>(
                ClaimResponse.from(missingPersonService.addClaim(id, user, req)),
                HttpStatus.CREATED);
    }

    @GetMapping("/{id}/claims")
    public ResponseEntity<List<ClaimResponse>> claims(
            @PathVariable String id,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        User user = tokenAuthService.requireUser(authHeader);
        return ResponseEntity.ok(missingPersonService.claimsFor(id, user));
    }

    // ------------------- staff tools -------------------

    @GetMapping("/admin/{id}")
    public ResponseEntity<MissingPersonResponse> staffGet(
            @PathVariable String id,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        tokenAuthService.requireRole(authHeader, Role.ADMIN, Role.RESPONSE_TEAM);
        return ResponseEntity.ok(MissingPersonResponse.from(missingPersonService.get(id), true));
    }

    @GetMapping("/admin/all")
    public ResponseEntity<PageResponse<MissingPersonResponse>> staffList(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String q,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        tokenAuthService.requireRole(authHeader, Role.ADMIN, Role.RESPONSE_TEAM);
        return ResponseEntity.ok(missingPersonService.staffPage(page, size, status, q));
    }

    @GetMapping("/admin/{id}/sightings")
    public ResponseEntity<List<SightingResponse>> staffSightings(
            @PathVariable String id,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        tokenAuthService.requireRole(authHeader, Role.ADMIN, Role.RESPONSE_TEAM);
        return ResponseEntity.ok(missingPersonService.staffSightings(id));
    }

    @PatchMapping("/admin/{id}/sightings/{sightingId}")
    public ResponseEntity<SightingResponse> decideSighting(
            @PathVariable String id,
            @PathVariable String sightingId,
            @RequestBody Map<String, String> body,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        User actor = tokenAuthService.requireUser(authHeader);
        tokenAuthService.requireRole(authHeader, Role.ADMIN, Role.RESPONSE_TEAM);
        return ResponseEntity.ok(SightingResponse.from(
                missingPersonService.decideSighting(id, sightingId, body.get("state"), actor), true));
    }

    @PatchMapping("/admin/{id}/claims/{claimId}")
    public ResponseEntity<ClaimResponse> decideClaim(
            @PathVariable String id,
            @PathVariable String claimId,
            @RequestBody Map<String, String> body,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        User actor = tokenAuthService.requireUser(authHeader);
        tokenAuthService.requireRole(authHeader, Role.ADMIN, Role.RESPONSE_TEAM);
        return ResponseEntity.ok(ClaimResponse.from(
                missingPersonService.decideClaim(id, claimId, body.get("state"), body.get("note"), actor)));
    }
}
