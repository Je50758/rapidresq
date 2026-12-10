package com.disaster.controller;

import com.disaster.models.User;
import com.disaster.service.DashboardService;
import com.disaster.service.TokenAuthService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Role-aware dashboard payload for the signed-in account.
 */
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;
    private final TokenAuthService tokenAuthService;

    public DashboardController(DashboardService dashboardService, TokenAuthService tokenAuthService) {
        this.dashboardService = dashboardService;
        this.tokenAuthService = tokenAuthService;
    }

    @GetMapping("/me")
    public Map<String, Object> me(@RequestHeader(value = "Authorization", required = false) String authHeader) {
        User user = tokenAuthService.requireUser(authHeader);
        return dashboardService.forUser(user);
    }
}
