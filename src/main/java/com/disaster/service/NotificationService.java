package com.disaster.service;

import com.disaster.dto.NotificationDto;
import com.disaster.dto.NotificationPreferenceDto;
import com.disaster.dto.NotificationPreferenceUpdateRequest;
import com.disaster.exceptions.ResourceNotFoundException;
import com.disaster.models.NotificationPreference;
import com.disaster.models.User;
import com.disaster.models.UserNotification;
import com.disaster.repository.NotificationPreferenceRepository;
import com.disaster.repository.UserNotificationRepository;
import com.disaster.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Stores one alert row per user and decides who may receive an alert.
 *
 * <p>Preferences are applied before both the history row and the live push.
 * A user with no saved preferences gets every alert, so nothing is lost by
 * default. Settings are read per alert, which costs one small query per user
 * and keeps changes immediate.</p>
 */
@Service
public class NotificationService {

    public static final String CATEGORY_INCIDENT = "INCIDENT";
    public static final String CATEGORY_SOS = "SOS";
    public static final String CATEGORY_MISSING_PERSON = "MISSING_PERSON";
    public static final String CATEGORY_SYSTEM = "SYSTEM";

    private static final List<String> SEVERITIES = List.of("INFO", "SUCCESS", "WARNING", "CRITICAL");

    private final UserRepository userRepository;
    private final UserNotificationRepository notificationRepository;
    private final NotificationPreferenceRepository preferenceRepository;

    public NotificationService(UserRepository userRepository,
                               UserNotificationRepository notificationRepository,
                               NotificationPreferenceRepository preferenceRepository) {
        this.userRepository = userRepository;
        this.notificationRepository = notificationRepository;
        this.preferenceRepository = preferenceRepository;
    }

    /**
     * Saves the alert for every active user whose settings allow it and returns
     * the usernames that should get the live push.
     */
    public Set<String> deliver(Map<String, Object> alert) {
        String type = alert.get("type") != null ? String.valueOf(alert.get("type")) : "SYSTEM";
        String category = categoryFor(type);
        String severity = normalizeSeverity(alert.get("severity") != null ? String.valueOf(alert.get("severity")) : null);
        int rank = severityRank(severity);

        Set<String> recipients = new LinkedHashSet<>();
        List<UserNotification> batch = new ArrayList<>();
        for (User user : userRepository.findByActiveTrue()) {
            NotificationPreference prefs = preferenceOrDefault(user.getUsername());
            if (!prefs.isInAppEnabled()) continue;
            if (!categoryEnabled(prefs, category)) continue;
            if (rank < severityRank(prefs.getMinSeverity())) continue;

            batch.add(new UserNotification(
                    "NTF-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(Locale.ROOT),
                    user.getUsername(),
                    alert.get("id") != null ? String.valueOf(alert.get("id")) : null,
                    type,
                    category,
                    alert.get("title") != null ? String.valueOf(alert.get("title")) : "Alert",
                    alert.get("message") != null ? String.valueOf(alert.get("message")) : null,
                    severity,
                    alert.get("incidentId") != null ? String.valueOf(alert.get("incidentId")) : null));
            recipients.add(user.getUsername());
        }
        if (!batch.isEmpty()) {
            notificationRepository.saveAll(batch);
        }
        return recipients;
    }

    public List<NotificationDto> listForUser(String username, int limit, boolean unreadOnly, String category) {
        Pageable page = PageRequest.of(0, Math.max(1, Math.min(limit, 200)));
        List<UserNotification> rows = unreadOnly
                ? notificationRepository.findByUsernameAndReadFlagFalseOrderByCreatedAtDesc(username, page)
                : notificationRepository.findByUsernameOrderByCreatedAtDesc(username, page);
        String wanted = category != null && !category.isBlank() ? category.trim().toUpperCase(Locale.ROOT) : null;
        return rows.stream()
                .filter(n -> wanted == null || wanted.equals(n.getCategory()))
                .map(NotificationDto::from)
                .toList();
    }

    public long unreadCount(String username) {
        return notificationRepository.countByUsernameAndReadFlagFalse(username);
    }

    public NotificationDto markRead(String username, String notificationId) {
        UserNotification row = notificationRepository.findByIdAndUsername(notificationId, username)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Notification " + notificationId + " was not found for this user."));
        if (!row.isReadFlag()) {
            row.setReadFlag(true);
            row = notificationRepository.save(row);
        }
        return NotificationDto.from(row);
    }

    public long markAllRead(String username) {
        List<UserNotification> unread = notificationRepository
                .findByUsernameAndReadFlagFalseOrderByCreatedAtDesc(username, Pageable.unpaged());
        unread.forEach(n -> n.setReadFlag(true));
        if (!unread.isEmpty()) notificationRepository.saveAll(unread);
        return unread.size();
    }

    public NotificationPreferenceDto getPreferences(String username) {
        return NotificationPreferenceDto.from(preferenceOrDefault(username));
    }

    public NotificationPreferenceDto updatePreferences(String username, NotificationPreferenceUpdateRequest request) {
        NotificationPreference prefs = preferenceRepository.findById(username)
                .orElseGet(() -> new NotificationPreference(username));

        if (request.inAppEnabled() != null) prefs.setInAppEnabled(request.inAppEnabled());
        if (request.desktopEnabled() != null) prefs.setDesktopEnabled(request.desktopEnabled());
        if (request.incidentAlerts() != null) prefs.setIncidentAlerts(request.incidentAlerts());
        if (request.sosAlerts() != null) prefs.setSosAlerts(request.sosAlerts());
        if (request.missingPersonAlerts() != null) prefs.setMissingPersonAlerts(request.missingPersonAlerts());
        if (request.minSeverity() != null) {
            prefs.setMinSeverity(parseSeverity(request.minSeverity()));
        }
        prefs.setUpdatedAt(LocalDateTime.now());
        return NotificationPreferenceDto.from(preferenceRepository.save(prefs));
    }

    private NotificationPreference preferenceOrDefault(String username) {
        return preferenceRepository.findById(username).orElseGet(() -> new NotificationPreference(username));
    }

    private static boolean categoryEnabled(NotificationPreference prefs, String category) {
        return switch (category) {
            case CATEGORY_SOS -> prefs.isSosAlerts();
            case CATEGORY_MISSING_PERSON -> prefs.isMissingPersonAlerts();
            case CATEGORY_INCIDENT -> prefs.isIncidentAlerts();
            default -> true;
        };
    }

    /** Maps an alert type to the preference group it belongs to. */
    public static String categoryFor(String type) {
        String t = type == null ? "" : type.toUpperCase(Locale.ROOT);
        if (t.startsWith("SOS")) return CATEGORY_SOS;
        if (t.startsWith("MISSING") || t.startsWith("REUNIFICATION")) return CATEGORY_MISSING_PERSON;
        if (t.startsWith("INCIDENT") || t.equals("TEAM_DISPATCHED") || t.equals("FALSE_ALARM")) {
            return CATEGORY_INCIDENT;
        }
        return CATEGORY_SYSTEM;
    }

    public static int severityRank(String severity) {
        int idx = SEVERITIES.indexOf(normalizeSeverity(severity));
        return idx < 0 ? 0 : idx;
    }

    public static String normalizeSeverity(String severity) {
        if (severity == null) return "INFO";
        String s = severity.trim().toUpperCase(Locale.ROOT);
        return SEVERITIES.contains(s) ? s : "INFO";
    }

    private static String parseSeverity(String severity) {
        String s = severity == null ? "" : severity.trim().toUpperCase(Locale.ROOT);
        if (!SEVERITIES.contains(s)) {
            throw new IllegalArgumentException("Invalid minimum severity. Use one of: " + String.join(", ", SEVERITIES) + ".");
        }
        return s;
    }
}
