package com.disaster.service;

import com.disaster.models.DisasterType;
import com.disaster.models.Incident;
import com.disaster.models.IncidentStatus;
import com.disaster.models.ReliefNeed;
import com.disaster.models.ResponseTeam;
import com.disaster.observers.EmergencyEscalationNotifier;
import com.disaster.repository.IncidentRepository;
import com.disaster.repository.ReliefNeedRepository;
import com.disaster.repository.ResponseTeamRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Analytics module: aggregate counters, hotspots and response-time maths.
 * Read-only. Holds no incident state and never changes data.
 */
@Service
public class AnalyticsService {

    private final IncidentRepository incidentRepository;
    private final ResponseTeamRepository responseTeamRepository;
    private final ReliefNeedRepository reliefNeedRepository;
    private final EmergencyEscalationNotifier escalationNotifier;

    @Autowired
    public AnalyticsService(IncidentRepository incidentRepository,
                            ResponseTeamRepository responseTeamRepository,
                            ReliefNeedRepository reliefNeedRepository,
                            EmergencyEscalationNotifier escalationNotifier) {
        this.incidentRepository = incidentRepository;
        this.responseTeamRepository = responseTeamRepository;
        this.reliefNeedRepository = reliefNeedRepository;
        this.escalationNotifier = escalationNotifier;
    }

    public Map<DisasterType, Integer> getIncidentCountsByType() {
        Map<DisasterType, Integer> map = new EnumMap<>(DisasterType.class);
        for (DisasterType dt : DisasterType.values()) {
            map.put(dt, 0);
        }
        for (Incident inc : incidentRepository.findAll()) {
            map.put(inc.getDisasterType(), map.get(inc.getDisasterType()) + 1);
        }
        return map;
    }

    /**
     * Public KPI summary for the landing page and the guest dashboard.
     * Aggregate counts only - no usernames, donors or other personal data.
     */
    public Map<String, Object> getPublicStats() {
        List<Incident> allIncidents = incidentRepository.findAll();
        List<ResponseTeam> allTeams = responseTeamRepository.findAll();

        long activeCount = allIncidents.stream()
                .filter(i -> i.getStatus() != IncidentStatus.RESOLVED)
                .count();
        long verifiedCount = allIncidents.stream()
                .filter(i -> i.getStatus() == IncidentStatus.VERIFIED || i.getStatus() == IncidentStatus.IN_PROGRESS)
                .count();
        long dispatchedTeams = allTeams.stream()
                .filter(t -> !t.isAvailable())
                .count();
        double totalDonationsRaised = reliefNeedRepository.findAll().stream()
                .mapToDouble(ReliefNeed::getCollectedFundingBDT)
                .sum();

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("activeIncidents", activeCount);
        stats.put("verifiedIncidents", verifiedCount);
        stats.put("dispatchedTeams", dispatchedTeams);
        stats.put("totalTeams", allTeams.size());
        stats.put("averageResponseTimeMinutes", getAverageResponseTimeMinutes());
        stats.put("totalEscalations", escalationNotifier.getEscalationLogs().size());
        stats.put("totalDonationsRaised", totalDonationsRaised);
        stats.put("hotspots", getHotspots());
        return stats;
    }

    public List<Map<String, Object>> getHotspots() {
        Map<String, List<Incident>> grouped = new HashMap<>();
        for (Incident inc : incidentRepository.findAll()) {
            String loc = inc.getLocation() != null ? inc.getLocation().trim() : "Unknown";
            grouped.computeIfAbsent(loc, k -> new ArrayList<>()).add(inc);
        }

        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<String, List<Incident>> entry : grouped.entrySet()) {
            Map<String, Object> item = new HashMap<>();
            item.put("location", entry.getKey());
            item.put("count", entry.getValue().size());
            item.put("totalInjured", entry.getValue().stream().mapToInt(Incident::getInjuredCount).sum());
            item.put("primaryType", entry.getValue().get(0).getDisasterType().name());
            item.put("alertLevel", entry.getValue().size() >= 2 ? "HIGH RISK" : "MODERATE");
            result.add(item);
        }

        result.sort((a, b) -> Integer.compare((int) b.get("count"), (int) a.get("count")));
        return result;
    }

    public double getAverageResponseTimeMinutes() {
        List<Incident> resolved = incidentRepository.findByStatus(IncidentStatus.RESOLVED);
        if (resolved.isEmpty()) return 14.5; // Baseline estimate shown before the first resolution

        long totalMinutes = 0;
        for (Incident inc : resolved) {
            if (inc.getResolvedTimestamp() != null && inc.getTimestamp() != null) {
                totalMinutes += Math.max(1, Duration.between(inc.getTimestamp(), inc.getResolvedTimestamp()).toMinutes());
            } else {
                totalMinutes += 15;
            }
        }
        return Math.round(((double) totalMinutes / resolved.size()) * 10.0) / 10.0;
    }
}
