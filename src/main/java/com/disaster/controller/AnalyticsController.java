package com.disaster.controller;

import com.disaster.models.Role;
import com.disaster.service.InsightsService;
import com.disaster.service.TokenAuthService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Staff analytics series for the charts page. Read-only.
 */
@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final InsightsService insightsService;
    private final TokenAuthService tokenAuthService;

    @Autowired
    public AnalyticsController(InsightsService insightsService, TokenAuthService tokenAuthService) {
        this.insightsService = insightsService;
        this.tokenAuthService = tokenAuthService;
    }

    @GetMapping("/insights")
    public ResponseEntity<Map<String, Object>> insights(
            @RequestParam(defaultValue = "14") int days,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        tokenAuthService.requireRole(authHeader, Role.ADMIN, Role.RESPONSE_TEAM);
        return ResponseEntity.ok(insightsService.insights(days));
    }
}
