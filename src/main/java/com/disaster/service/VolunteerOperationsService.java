package com.disaster.service;

import com.disaster.exceptions.InvalidIncidentException;
import com.disaster.models.ResponseTeam;
import com.disaster.models.Role;
import com.disaster.models.User;
import com.disaster.models.Volunteer;
import com.disaster.models.VolunteerSignal;
import com.disaster.models.VolunteerTeamType;
import com.disaster.observers.StatusLogger;
import com.disaster.observers.VolunteerNotifier;
import com.disaster.repository.ResponseTeamRepository;
import com.disaster.repository.VolunteerSignalRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Volunteer operations module: the registry, deployment signals, inbox and broadcasts.
 * Owns the signal sequence. Incident dispatch itself stays in the core service.
 */
@Service
public class VolunteerOperationsService {

    private static final Logger log = LoggerFactory.getLogger(VolunteerOperationsService.class);

    private final VolunteerSignalRepository volunteerSignalRepository;
    private final ResponseTeamRepository responseTeamRepository;
    private final UserAuthenticationService userAuthService;
    private final StatusLogger statusLogger;
    private final VolunteerNotifier volunteerNotifier;

    private int signalCounter = 1;

    @Autowired
    public VolunteerOperationsService(VolunteerSignalRepository volunteerSignalRepository,
                                      ResponseTeamRepository responseTeamRepository,
                                      UserAuthenticationService userAuthService,
                                      StatusLogger statusLogger,
                                      VolunteerNotifier volunteerNotifier) {
        this.volunteerSignalRepository = volunteerSignalRepository;
        this.responseTeamRepository = responseTeamRepository;
        this.userAuthService = userAuthService;
        this.statusLogger = statusLogger;
        this.volunteerNotifier = volunteerNotifier;
    }

    /**
     * ADMIN-ONLY volunteer registry: all volunteer units grouped by their team type,
     * plus individual volunteer accounts per type.
     */
    public Map<String, Object> getVolunteerRegistry() {
        Map<String, Object> registry = new LinkedHashMap<>();

        Map<String, List<Map<String, Object>>> unitsByType = new LinkedHashMap<>();
        for (VolunteerTeamType type : VolunteerTeamType.values()) {
            unitsByType.put(type.name(), new ArrayList<>());
        }
        for (ResponseTeam team : responseTeamRepository.findAll()) {
            if (team instanceof Volunteer v && v.getTeamType() != null) {
                Map<String, Object> unit = new LinkedHashMap<>();
                unit.put("teamId", v.getId());
                unit.put("name", v.getName());
                unit.put("teamType", v.getTeamType().name());
                unit.put("teamTypeLabel", v.getTeamType().getIcon() + " " + v.getTeamType().getDisplayName());
                unit.put("memberCount", v.getVolunteerMemberCount());
                unit.put("district", v.getCommunityDistrict());
                unit.put("contact", v.getContactNumber());
                unit.put("leader", v.getLeaderName());
                unit.put("status", v.getStatus().name());
                unit.put("missionLocked", v.isMissionLocked());
                unit.put("lastLat", v.getLastLatitude());
                unit.put("lastLon", v.getLastLongitude());
                unit.put("skillTags", v.getSkillTags());
                unitsByType.get(v.getTeamType().name()).add(unit);
            }
        }
        registry.put("unitsByType", unitsByType);

        Map<String, List<Map<String, Object>>> accountsByType = new LinkedHashMap<>();
        for (VolunteerTeamType type : VolunteerTeamType.values()) {
            accountsByType.put(type.name(), new ArrayList<>());
        }
        for (User u : userAuthService.getAllUsers()) {
            if (u.getRole() == Role.VOLUNTEER && u.getVolunteerTeamType() != null) {
                Map<String, Object> acc = new LinkedHashMap<>();
                acc.put("username", u.getUsername());
                acc.put("trustScore", u.getTrustScore());
                acc.put("active", u.isActive());
                acc.put("teamType", u.getVolunteerTeamType().name());
                acc.put("teamTypeLabel", u.getVolunteerTeamType().getIcon() + " " + u.getVolunteerTeamType().getDisplayName());
                accountsByType.get(u.getVolunteerTeamType().name()).add(acc);
            }
        }
        registry.put("accountsByType", accountsByType);

        return registry;
    }

    /**
     * ADMIN: sends a signal (deployment confirmation, standby, stand-down, move, broadcast)
     * to a volunteer team and/or user. Persisted so volunteers see it in their inbox.
     */
    public synchronized VolunteerSignal sendVolunteerSignal(VolunteerSignal.SignalType type, String targetTeamId,
                                                            String targetUsername, String incidentId,
                                                            String message, String location, String adminUsername)
            throws InvalidIncidentException {
        if ((targetTeamId == null || targetTeamId.isBlank())
                && (targetUsername == null || targetUsername.isBlank())) {
            throw new InvalidIncidentException("Signal needs a target team or volunteer username.");
        }
        if (targetTeamId != null && !targetTeamId.isBlank()
                && responseTeamRepository.findById(targetTeamId).isEmpty()) {
            throw new InvalidIncidentException("Volunteer team not found: " + targetTeamId);
        }

        String signalId = "SIG-" + String.format("%04d", signalCounter++);
        VolunteerSignal signal = new VolunteerSignal(signalId, type, targetTeamId, targetUsername,
                incidentId, message, location, adminUsername);
        VolunteerSignal saved = volunteerSignalRepository.save(signal);

        log.info("📡 [VOLUNTEER SIGNAL] {} -> team={} user={} (incident: {})", type, targetTeamId, targetUsername, incidentId);

        if (type == VolunteerSignal.SignalType.DEPLOYMENT_CONFIRMED) {
            String alertMsg = "ADMIN CONFIRMED DEPLOYMENT: " + (message != null ? message : "Proceed to assigned mission.");
            volunteerNotifier.getActiveAlerts(); // touch to keep feed warm
            statusLogger.logExternal("SIGNAL_SENT", incidentId != null ? incidentId : "-",
                    "Deployment confirmed for team " + targetTeamId + ": " + alertMsg);
        }
        return saved;
    }

    /** Every signal, newest first (admin view). */
    public List<VolunteerSignal> getAllSignals() {
        List<VolunteerSignal> all = volunteerSignalRepository.findAll();
        all.sort((a, b) -> b.getSentAt().compareTo(a.getSentAt()));
        return all;
    }

    public List<VolunteerSignal> getSignalsForVolunteer(String username, String teamId) {
        List<VolunteerSignal> result = new ArrayList<>();
        if (teamId != null && !teamId.isBlank()) {
            result.addAll(volunteerSignalRepository.findByTargetTeamIdOrderBySentAtDesc(teamId));
        }
        if (username != null && !username.isBlank()) {
            result.addAll(volunteerSignalRepository.findByTargetUsernameOrderBySentAtDesc(username));
        }
        result.sort((a, b) -> b.getSentAt().compareTo(a.getSentAt()));
        return result;
    }

    /**
     * A volunteer's full inbox: signals addressed to their username PLUS signals sent to
     * any volunteer unit sharing their team type.
     */
    public List<VolunteerSignal> getInboxForUser(User user) {
        Map<String, VolunteerSignal> unique = new LinkedHashMap<>();

        volunteerSignalRepository.findByTargetUsernameOrderBySentAtDesc(user.getUsername())
                .forEach(s -> unique.putIfAbsent(s.getSignalId(), s));

        if (user.getRole() == Role.VOLUNTEER && user.getVolunteerTeamType() != null) {
            for (ResponseTeam team : responseTeamRepository.findAll()) {
                if (team instanceof Volunteer v && v.getTeamType() == user.getVolunteerTeamType()) {
                    volunteerSignalRepository.findByTargetTeamIdOrderBySentAtDesc(team.getId())
                            .forEach(s -> unique.putIfAbsent(s.getSignalId(), s));
                }
            }
        }

        List<VolunteerSignal> result = new ArrayList<>(unique.values());
        result.sort((a, b) -> b.getSentAt().compareTo(a.getSentAt()));
        return result;
    }

    public synchronized VolunteerSignal acknowledgeSignal(String signalId, String username)
            throws InvalidIncidentException {
        VolunteerSignal signal = volunteerSignalRepository.findById(signalId)
                .orElseThrow(() -> new InvalidIncidentException("Signal not found: " + signalId));
        signal.setStatus(VolunteerSignal.SignalStatus.ACKNOWLEDGED);
        signal.setAcknowledgedAt(LocalDateTime.now());
        return volunteerSignalRepository.save(signal);
    }

    /**
     * ADMIN: broadcast alert to all volunteer units of given team types (or all when null).
     */
    public synchronized List<VolunteerSignal> broadcastToVolunteers(List<VolunteerTeamType> types, String message,
                                                                    String incidentId, String adminUsername)
            throws InvalidIncidentException {
        List<VolunteerSignal> sent = new ArrayList<>();
        for (ResponseTeam team : responseTeamRepository.findAll()) {
            if (team instanceof Volunteer v) {
                if (types == null || types.isEmpty() || (v.getTeamType() != null && types.contains(v.getTeamType()))) {
                    String signalId = "SIG-" + String.format("%04d", signalCounter++);
                    VolunteerSignal signal = new VolunteerSignal(signalId,
                            VolunteerSignal.SignalType.BROADCAST, v.getId(), null,
                            incidentId, message, null, adminUsername);
                    sent.add(volunteerSignalRepository.save(signal));
                }
            }
        }
        statusLogger.logExternal("BROADCAST", incidentId != null ? incidentId : "-",
                "Broadcast to " + sent.size() + " volunteer units: " + message);
        return sent;
    }
}
