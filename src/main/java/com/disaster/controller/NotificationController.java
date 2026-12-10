package com.disaster.controller;

import com.disaster.dto.NotificationDto;
import com.disaster.dto.NotificationPreferenceDto;
import com.disaster.dto.NotificationPreferenceUpdateRequest;
import com.disaster.models.User;
import com.disaster.service.NotificationService;
import com.disaster.service.TokenAuthService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * A user's own notification history and settings. Every route needs a session and
 * can only see or change the caller's own rows.
 */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final TokenAuthService tokenAuthService;

    @Autowired
    public NotificationController(NotificationService notificationService, TokenAuthService tokenAuthService) {
        this.notificationService = notificationService;
        this.tokenAuthService = tokenAuthService;
    }

    @GetMapping
    public ResponseEntity<List<NotificationDto>> list(
            @RequestParam(defaultValue = "50") int limit,
            @RequestParam(defaultValue = "false") boolean unread,
            @RequestParam(required = false) String category,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        User user = tokenAuthService.requireUser(authHeader);
        return ResponseEntity.ok(notificationService.listForUser(user.getUsername(), limit, unread, category));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<Map<String, Object>> unreadCount(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        User user = tokenAuthService.requireUser(authHeader);
        return ResponseEntity.ok(Map.of("unread", notificationService.unreadCount(user.getUsername())));
    }

    @PostMapping("/{id}/read")
    public ResponseEntity<NotificationDto> markRead(
            @PathVariable String id,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        User user = tokenAuthService.requireUser(authHeader);
        return ResponseEntity.ok(notificationService.markRead(user.getUsername(), id));
    }

    @PostMapping("/read-all")
    public ResponseEntity<Map<String, Object>> markAllRead(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        User user = tokenAuthService.requireUser(authHeader);
        return ResponseEntity.ok(Map.of("marked", notificationService.markAllRead(user.getUsername())));
    }

    @GetMapping("/preferences")
    public ResponseEntity<NotificationPreferenceDto> getPreferences(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        User user = tokenAuthService.requireUser(authHeader);
        return ResponseEntity.ok(notificationService.getPreferences(user.getUsername()));
    }

    @PutMapping("/preferences")
    public ResponseEntity<NotificationPreferenceDto> updatePreferences(
            @RequestBody NotificationPreferenceUpdateRequest request,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        User user = tokenAuthService.requireUser(authHeader);
        return ResponseEntity.ok(notificationService.updatePreferences(user.getUsername(), request));
    }
}
