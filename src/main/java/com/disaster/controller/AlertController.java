package com.disaster.controller;

import com.disaster.models.Role;
import com.disaster.service.AlertService;
import com.disaster.service.TokenAuthService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

/**
 * Push alert channel for signed-in users. Browsers get live alerts over
 * server-sent events; recent history is available for pages that just opened.
 */
@RestController
@RequestMapping("/api/alerts")
public class AlertController {

    private final AlertService alertService;
    private final TokenAuthService tokenAuthService;

    @Autowired
    public AlertController(AlertService alertService, TokenAuthService tokenAuthService) {
        this.alertService = alertService;
        this.tokenAuthService = tokenAuthService;
    }

    /** EventSource cannot send headers, so the session token arrives as a query parameter. */
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestParam(required = false) String token) {
        return alertService.subscribe(tokenAuthService.requireUser(token).getUsername());
    }

    @GetMapping("/recent")
    public ResponseEntity<List<Map<String, Object>>> recent(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        tokenAuthService.requireUser(authHeader);
        return ResponseEntity.ok(alertService.getRecent());
    }

    /** Admin demo button: push one test alert to every open browser. */
    @PostMapping("/test")
    public ResponseEntity<Map<String, Object>> test(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        tokenAuthService.requireRole(authHeader, Role.ADMIN);
        Map<String, Object> alert = alertService.publish(
                "TEST", "Test alert delivered",
                "This is a live alert pushed from the RapidResQ command center.",
                "INFO", null);
        return ResponseEntity.ok(alert);
    }
}
