package com.disaster.controller;

import com.disaster.dto.SafeLocationDto;
import com.disaster.dto.SafeLocationRequest;
import com.disaster.models.Role;
import com.disaster.service.SafeLocationService;
import com.disaster.service.TokenAuthService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Shelter and hospital finder. Reading is public; editing needs an administrator.
 */
@RestController
@RequestMapping("/api/safe-locations")
public class SafeLocationController {

    private final SafeLocationService service;
    private final TokenAuthService tokenAuthService;

    @Autowired
    public SafeLocationController(SafeLocationService service, TokenAuthService tokenAuthService) {
        this.service = service;
        this.tokenAuthService = tokenAuthService;
    }

    @GetMapping
    public ResponseEntity<List<SafeLocationDto>> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) Integer minCapacity,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lon,
            @RequestParam(required = false) Double radiusKm) {
        return ResponseEntity.ok(service.search(q, type, minCapacity, lat, lon, radiusKm));
    }

    @GetMapping("/types")
    public ResponseEntity<List<String>> types() {
        return ResponseEntity.ok(service.typeOptions());
    }

    @GetMapping("/admin/all")
    public ResponseEntity<List<SafeLocationDto>> adminList(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) Integer minCapacity,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lon,
            @RequestParam(required = false) Double radiusKm,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        tokenAuthService.requireRole(authHeader, Role.ADMIN);
        return ResponseEntity.ok(service.listAll(q, type, minCapacity, lat, lon, radiusKm));
    }

    @GetMapping("/admin/{id}")
    public ResponseEntity<SafeLocationDto> adminGet(
            @PathVariable String id,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        tokenAuthService.requireRole(authHeader, Role.ADMIN);
        return ResponseEntity.ok(service.getForStaff(id));
    }

    @GetMapping("/{id}")
    public ResponseEntity<SafeLocationDto> get(@PathVariable String id) {
        return ResponseEntity.ok(service.get(id));
    }

    @PostMapping
    public ResponseEntity<SafeLocationDto> create(
            @Valid @RequestBody SafeLocationRequest request,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        tokenAuthService.requireRole(authHeader, Role.ADMIN);
        return new ResponseEntity<>(service.create(request), HttpStatus.CREATED);
    }

    @PutMapping("/{id}")
    public ResponseEntity<SafeLocationDto> update(
            @PathVariable String id,
            @Valid @RequestBody SafeLocationRequest request,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        tokenAuthService.requireRole(authHeader, Role.ADMIN);
        return ResponseEntity.ok(service.update(id, request));
    }

    @PatchMapping("/{id}/active")
    public ResponseEntity<SafeLocationDto> setActive(
            @PathVariable String id,
            @RequestBody Map<String, Boolean> body,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        tokenAuthService.requireRole(authHeader, Role.ADMIN);
        Boolean active = body.get("active");
        if (active == null) {
            throw new IllegalArgumentException("Field 'active' is required.");
        }
        return ResponseEntity.ok(service.setActive(id, active));
    }
}
