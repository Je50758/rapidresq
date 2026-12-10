package com.disaster.controller;

import com.disaster.models.Incident;
import com.disaster.models.MissionReport;
import com.disaster.models.ResponseTeam;
import com.disaster.models.SafeLocation;
import com.disaster.service.AiVerificationService;
import com.disaster.service.DisasterManagementService;
import com.disaster.service.GeoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Public transparency endpoints - no authentication required.
 * After a disaster is resolved, the community report (summary, available
 * resources, nearby shelters & safe areas) is visible to everyone.
 */
@RestController
@RequestMapping("/api/public")
public class PublicInfoController {

    private final DisasterManagementService disasterService;
    private final AiVerificationService aiVerificationService;
    private final GeoService geoService;

    @Autowired
    public PublicInfoController(DisasterManagementService disasterService,
                                AiVerificationService aiVerificationService,
                                GeoService geoService) {
        this.disasterService = disasterService;
        this.aiVerificationService = aiVerificationService;
        this.geoService = geoService;
    }

    /** Public community reports: every resolved incident's mission report. */
    @GetMapping("/mission-reports")
    public ResponseEntity<List<MissionReport>> getPublicMissionReports() {
        return ResponseEntity.ok(disasterService.getPublicMissionReports());
    }

    /**
     * Public KPI summary for the landing page and the guest dashboard.
     * Aggregate counts only, so anonymous visitors see live numbers without signing in.
     */
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getPublicStats() {
        return ResponseEntity.ok(disasterService.getPublicStats());
    }

    /**
     * Live situation map: incidents, response units and safe areas with coordinates.
     * Free-text addresses are placed with the offline gazetteer when GPS is absent.
     * Each incident carries its AI authenticity score (no personal data).
     */
    @GetMapping("/incidents/map")
    public ResponseEntity<Map<String, Object>> getMapData() {
        List<Map<String, Object>> incidents = new ArrayList<>();
        for (Incident inc : disasterService.getAllIncidents()) {
            double[] pos = geoService.resolve(inc.getLocation(), inc.getLatitude(), inc.getLongitude());
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", inc.getId());
            item.put("disasterType", inc.getDisasterType().name());
            item.put("location", inc.getLocation());
            item.put("severity", inc.getSeverity() != null ? inc.getSeverity().name() : "LOW");
            item.put("status", inc.getStatus().name());
            item.put("injuredCount", inc.getInjuredCount());
            item.put("reportCount", inc.getReportCount());
            item.put("priority", Math.round(inc.getPriority() * 10) / 10.0);
            item.put("latitude", pos[0]);
            item.put("longitude", pos[1]);
            item.put("gpsExact", geoService.isValid(inc.getLatitude(), inc.getLongitude()));
            item.put("reportedAt", inc.getFormattedTimestamp());
            item.put("description", inc.getDescription());
            item.put("assignedTeamId", inc.getAssignedTeamId());
            item.putAll(aiVerificationService.summary(inc));
            incidents.add(item);
        }

        List<Map<String, Object>> teams = new ArrayList<>();
        for (ResponseTeam team : disasterService.getAllResponseTeams()) {
            double[] pos = geoService.resolve(team.getBaseStation(), team.getBaseLatitude(), team.getBaseLongitude());
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", team.getId());
            item.put("name", team.getName());
            item.put("specialization", team.getSpecialization());
            item.put("status", team.getStatus() != null ? team.getStatus().name() : "AVAILABLE");
            item.put("available", team.isAvailable());
            item.put("currentIncidentId", team.getCurrentIncidentId());
            item.put("latitude", pos[0]);
            item.put("longitude", pos[1]);
            teams.add(item);
        }

        List<Map<String, Object>> shelters = new ArrayList<>();
        for (SafeLocation safe : disasterService.getAllSafeLocations()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", safe.getLocationId());
            item.put("name", safe.getName());
            item.put("address", safe.getAddress());
            item.put("type", safe.getType() != null ? safe.getType().name() : "SHELTER");
            item.put("latitude", safe.getLatitude());
            item.put("longitude", safe.getLongitude());
            item.put("capacity", safe.getCapacityPersons());
            item.put("water", safe.isHasWaterSupply());
            item.put("medical", safe.isHasMedicalPoint());
            shelters.add(item);
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("incidents", incidents);
        payload.put("teams", teams);
        payload.put("shelters", shelters);
        payload.put("center", Map.of("lat", GeoService.BD_CENTER_LAT, "lon", GeoService.BD_CENTER_LON));
        payload.put("count", incidents.size());
        return ResponseEntity.ok(payload);
    }
}
