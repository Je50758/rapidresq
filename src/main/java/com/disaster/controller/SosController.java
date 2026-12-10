package com.disaster.controller;

import com.disaster.dto.SosRequestDto;
import com.disaster.dto.SosResponseDto;
import com.disaster.models.Role;
import com.disaster.models.SosRequest;
import com.disaster.models.User;
import com.disaster.service.SosService;
import com.disaster.service.TokenAuthService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

/**
 * SOS emergency requests. This is an internal assistance queue; it does not contact
 * government emergency services.
 */
@RestController
@RequestMapping("/api/sos")
public class SosController {

    private final SosService sosService;
    private final TokenAuthService tokenAuthService;

    @Autowired
    public SosController(SosService sosService, TokenAuthService tokenAuthService) {
        this.sosService = sosService;
        this.tokenAuthService = tokenAuthService;
    }

    @PostMapping
    public ResponseEntity<SosResponseDto> create(
            @Valid @RequestBody SosRequestDto dto,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        User user = tokenAuthService.requireUser(authHeader);
        return new ResponseEntity<>(SosResponseDto.from(sosService.create(user, dto)), HttpStatus.CREATED);
    }

    @GetMapping("/{id}")
    public ResponseEntity<SosResponseDto> get(
            @PathVariable String id,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        User user = tokenAuthService.requireUser(authHeader);
        SosRequest request = sosService.get(id);
        if (!request.getUsername().equalsIgnoreCase(user.getUsername())
                && user.getRole() != Role.ADMIN && user.getRole() != Role.RESPONSE_TEAM) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only view your own SOS requests.");
        }
        return ResponseEntity.ok(SosResponseDto.from(request));
    }

    @GetMapping("/my-requests")
    public ResponseEntity<List<SosResponseDto>> myRequests(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        User user = tokenAuthService.requireUser(authHeader);
        return ResponseEntity.ok(sosService.listForUser(user.getUsername()).stream()
                .map(SosResponseDto::from).toList());
    }

    /** Staff queue: every open SOS request, newest first. */
    @GetMapping("/active")
    public ResponseEntity<List<SosResponseDto>> active(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        tokenAuthService.requireRole(authHeader, Role.ADMIN, Role.RESPONSE_TEAM);
        return ResponseEntity.ok(sosService.listActive().stream()
                .map(SosResponseDto::from).toList());
    }

    /** Staff queue including closed requests (history view). */
    @GetMapping("/all")
    public ResponseEntity<List<SosResponseDto>> all(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        tokenAuthService.requireRole(authHeader, Role.ADMIN, Role.RESPONSE_TEAM);
        return ResponseEntity.ok(sosService.listAll().stream()
                .map(SosResponseDto::from).toList());
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<SosResponseDto> changeStatus(
            @PathVariable String id,
            @RequestBody Map<String, String> body,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        User actor = tokenAuthService.requireUser(authHeader);
        SosRequest updated = sosService.changeStatus(id,
                SosService.parseStatus(body.get("status")),
                body.get("note"),
                body.get("teamId"),
                actor);
        return ResponseEntity.ok(SosResponseDto.from(updated));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<SosResponseDto> cancel(
            @PathVariable String id,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        User actor = tokenAuthService.requireUser(authHeader);
        return ResponseEntity.ok(SosResponseDto.from(sosService.cancel(id, actor)));
    }
}
