package com.disaster.controller;

import com.disaster.dto.IncidentReportDto;
import com.disaster.dto.IncidentSummaryDto;
import com.disaster.dto.PageResponse;
import com.disaster.dto.TeamRecommendationDto;
import com.disaster.exceptions.InvalidIncidentException;
import com.disaster.exceptions.NoTeamAvailableException;
import com.disaster.exceptions.ResourceNotFoundException;
import com.disaster.models.*;
import com.disaster.service.AlertService;
import com.disaster.service.DisasterManagementService;
import com.disaster.service.DispatchRecommendationService;
import com.disaster.service.IncidentSearchService;
import com.disaster.service.TokenAuthService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * REST controller for emergency incident reporting, priority triage retrieval,
 * citizen confirmation, and operational dispatch.
 * <p>
 * Mutating endpoints require a valid session token; dispatch / resolve / hoax
 * marking are additionally restricted to ADMIN and RESPONSE_TEAM roles.
 */
@RestController
@RequestMapping("/api/incidents")
public class IncidentController {

    private final DisasterManagementService disasterService;
    private final TokenAuthService tokenAuthService;
    private final AlertService alertService;
    private final IncidentSearchService incidentSearchService;
    private final DispatchRecommendationService dispatchRecommendationService;

    @Autowired
    public IncidentController(DisasterManagementService disasterService, TokenAuthService tokenAuthService,
                              AlertService alertService, IncidentSearchService incidentSearchService,
                              DispatchRecommendationService dispatchRecommendationService) {
        this.disasterService = disasterService;
        this.tokenAuthService = tokenAuthService;
        this.alertService = alertService;
        this.incidentSearchService = incidentSearchService;
        this.dispatchRecommendationService = dispatchRecommendationService;
    }

    @GetMapping
    public ResponseEntity<List<Incident>> getAllIncidents() {
        return ResponseEntity.ok(disasterService.getAllIncidents());
    }

    /**
     * Paged, filtered incident list for dashboards and tables.
     * Public-safe summary objects (no reporter identity), with AI authenticity scores.
     *
     * @param page  zero-based page number
     * @param size  page size, 1..100
     * @param type  FIRE, FLOOD, ACCIDENT, EARTHQUAKE (optional)
     * @param severity LOW, MODERATE, HIGH, CRITICAL (optional)
     * @param status REPORTED, VERIFIED, IN_PROGRESS, RESOLVED (optional)
     * @param q     text match on id, location or description (optional)
     * @param sort  priority|reportedAt|severity|id, asc|desc (default priority,desc)
     */
    @GetMapping("/search")
    public ResponseEntity<PageResponse<IncidentSummaryDto>> searchIncidents(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String sort) {
        return ResponseEntity.ok(incidentSearchService.search(page, size, type, severity, status, q, sort));
    }

    /**
     * Ranked, explainable dispatch advice for one incident. Staff only.
     * Each unit carries a weighted score, the five component scores and short reasons.
     */
    @GetMapping("/{id}/dispatch-recommendations")
    public ResponseEntity<Map<String, Object>> dispatchRecommendations(
            @PathVariable String id,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        tokenAuthService.requireRole(authHeader, Role.ADMIN, Role.RESPONSE_TEAM);
        Incident incident = disasterService.getIncidentById(id);
        if (incident == null) {
            throw new ResourceNotFoundException("Incident not found with ID: " + id);
        }

        List<TeamRecommendationDto> ranked = dispatchRecommendationService
                .rank(incident, disasterService.getAllResponseTeams());

        Map<String, Object> res = new HashMap<>();
        res.put("incidentId", incident.getId());
        res.put("disasterType", incident.getDisasterType().name());
        res.put("generatedAt", java.time.LocalDateTime.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        res.put("weights", DispatchRecommendationService.WEIGHTS);
        res.put("recommendations", ranked);
        return ResponseEntity.ok(res);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Incident> getIncidentById(@PathVariable String id) {
        Incident incident = disasterService.getIncidentById(id);
        if (incident == null) {
            throw new ResourceNotFoundException("Incident not found with ID: " + id);
        }
        return ResponseEntity.ok(incident);
    }

    @PostMapping
    public ResponseEntity<Incident> reportIncident(
            @Valid @RequestBody IncidentReportDto dto,
            @RequestHeader(value = "Authorization", required = false) String authHeader) throws InvalidIncidentException {

        // Reporting requires a session; reporter identity always comes from the token.
        User currentUser = tokenAuthService.requireUser(authHeader);
        String reporter = currentUser.getUsername();
        int trustScore = currentUser.getTrustScore();

        String incidentId = disasterService.generateNextIncidentId();
        Incident incident;

        if (dto.getDisasterType() == null) {
            throw new InvalidIncidentException("Disaster type is required.");
        }

        switch (dto.getDisasterType()) {
            case FIRE:
                incident = new FireIncident(
                        incidentId,
                        dto.getLocation(),
                        dto.getInjuredCount(),
                        dto.getSeverity(),
                        reporter,
                        trustScore,
                        dto.getDescription(),
                        dto.getFireAlarmLevel(),
                        dto.getChemicalOrGasHazard()
                );
                break;
            case FLOOD:
                incident = new FloodIncident(
                        incidentId,
                        dto.getLocation(),
                        dto.getInjuredCount(),
                        dto.getSeverity(),
                        reporter,
                        trustScore,
                        dto.getDescription(),
                        dto.getWaterLevelMeters(),
                        dto.getStrandedPeopleCount()
                );
                break;
            case ACCIDENT:
                incident = new AccidentIncident(
                        incidentId,
                        dto.getLocation(),
                        dto.getInjuredCount(),
                        dto.getSeverity(),
                        reporter,
                        trustScore,
                        dto.getDescription(),
                        dto.getVehiclesInvolved(),
                        dto.getHighwayOrTrain()
                );
                break;
            case EARTHQUAKE:
                incident = new EarthquakeIncident(
                        incidentId,
                        dto.getLocation(),
                        dto.getInjuredCount(),
                        dto.getSeverity(),
                        reporter,
                        trustScore,
                        dto.getDescription(),
                        dto.getMagnitudeRichter(),
                        dto.getCollapsedBuildingsCount()
                );
                break;
            default:
                throw new InvalidIncidentException("Unsupported disaster type: " + dto.getDisasterType());
        }

        if (dto.getLatitude() != null && dto.getLongitude() != null) {
            incident.setLatitude(dto.getLatitude());
            incident.setLongitude(dto.getLongitude());
        }

        Incident saved = disasterService.reportIncident(incident);
        alertService.publish("INCIDENT_REPORTED",
                "New " + saved.getDisasterType().name().toLowerCase() + " reported",
                saved.getSeverity().name() + " alert at " + saved.getLocation() + ". Priority " + Math.round(saved.getPriority()) + ".",
                saved.getSeverity().name(), saved.getId());
        return new ResponseEntity<>(saved, HttpStatus.CREATED);
    }

    /**
     * Crowd confirmation. Requires a session; each account may confirm an incident once.
     */
    @PostMapping("/{id}/confirm")
    public ResponseEntity<Incident> confirmIncident(
            @PathVariable String id,
            @RequestHeader(value = "Authorization", required = false) String authHeader) throws InvalidIncidentException {

        User currentUser = tokenAuthService.requireUser(authHeader);
        boolean wasReported = disasterService.getIncidentById(id) != null
                && disasterService.getIncidentById(id).getStatus() == IncidentStatus.REPORTED;
        Incident updated = disasterService.addConfirmingReport(id, currentUser.getUsername());
        if (wasReported && updated.getStatus() == IncidentStatus.VERIFIED) {
            alertService.publish("INCIDENT_VERIFIED", "Incident verified by citizens",
                    updated.getId() + " at " + updated.getLocation() + " reached 3 independent confirmations.",
                    "SUCCESS", updated.getId());
        }
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/{id}/assign-team")
    public ResponseEntity<Map<String, Object>> assignTeam(
            @PathVariable String id,
            @RequestHeader(value = "Authorization", required = false) String authHeader)
            throws InvalidIncidentException, NoTeamAvailableException {

        // RESPONSE_TEAM coordinates field operations and may dispatch the best-fit
        // professional unit; moderation stays admin-only (see /false-alarm).
        tokenAuthService.requireRole(authHeader, Role.ADMIN, Role.RESPONSE_TEAM);

        ResponseTeam team = disasterService.assignTeam(id);
        Incident incident = disasterService.getIncidentById(id);

        alertService.publish("TEAM_DISPATCHED", "Response unit dispatched",
                team.getName() + " is moving to " + incident.getLocation() + ".",
                "WARNING", incident.getId());

        Map<String, Object> res = new HashMap<>();
        res.put("message", "Team " + team.getName() + " successfully dispatched.");
        res.put("team", team);
        res.put("incident", incident);
        return ResponseEntity.ok(res);
    }

    @PostMapping("/{id}/resolve")
    public ResponseEntity<Map<String, Object>> resolveIncident(
            @PathVariable String id,
            @RequestHeader(value = "Authorization", required = false) String authHeader) throws InvalidIncidentException {

        // Field crews close out their own missions; only moderators may penalize
        // reporters (false-alarm remains admin-only).
        tokenAuthService.requireRole(authHeader, Role.ADMIN, Role.RESPONSE_TEAM);

        User admin = tokenAuthService.requireUser(authHeader);
        Incident resolved = disasterService.resolveIncident(id, admin.getUsername());
        alertService.publish("INCIDENT_RESOLVED", "Incident resolved",
                resolved.getId() + " at " + resolved.getLocation() + " is closed and the units are released.",
                "SUCCESS", resolved.getId());
        Map<String, Object> res = new HashMap<>();
        res.put("message", "Incident marked as RESOLVED. Response units released.");
        res.put("incident", resolved);
        return ResponseEntity.ok(res);
    }

    @PostMapping("/{id}/false-alarm")
    public ResponseEntity<Map<String, Object>> markFalseAlarm(
            @PathVariable String id,
            @RequestHeader(value = "Authorization", required = false) String authHeader) throws InvalidIncidentException {

        tokenAuthService.requireRole(authHeader, Role.ADMIN);

        Incident incident = disasterService.markIncidentAsFalseAlarm(id);
        alertService.publish("FALSE_ALARM", "False alarm cleared",
                incident.getId() + " at " + incident.getLocation() + " was marked as a false alarm.",
                "INFO", incident.getId());
        Map<String, Object> res = new HashMap<>();
        res.put("message", "Incident marked as FALSE ALARM. Reporter penalized -20 Trust Score.");
        res.put("incident", incident);
        return ResponseEntity.ok(res);
    }
}
