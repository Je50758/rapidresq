package com.disaster.service;

import com.disaster.models.*;
import com.disaster.repository.*;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Role-aware dashboard payload. Each account sees its own reports, its own SOS
 * requests and its own missing-person cases. Staff also see the open queue.
 * Read-only; no personal contact details leave this service.
 */
@Service
public class DashboardService {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final IncidentRepository incidentRepository;
    private final SosRequestRepository sosRepository;
    private final MissingPersonRepository missingPersonRepository;
    private final InventoryItemRepository itemRepository;
    private final ResponseTeamRepository teamRepository;

    public DashboardService(IncidentRepository incidentRepository,
                            SosRequestRepository sosRepository,
                            MissingPersonRepository missingPersonRepository,
                            InventoryItemRepository itemRepository,
                            ResponseTeamRepository teamRepository) {
        this.incidentRepository = incidentRepository;
        this.sosRepository = sosRepository;
        this.missingPersonRepository = missingPersonRepository;
        this.itemRepository = itemRepository;
        this.teamRepository = teamRepository;
    }

    public Map<String, Object> forUser(User user) {
        String username = user.getUsername();
        Role role = user.getRole();
        List<Incident> accidents = incidentRepository.findAll();
        List<SosRequest> sos = sosRepository.findAll();
        List<MissingPerson> missing = missingPersonRepository.findAll();

        List<Map<String, Object>> myReports = new ArrayList<>();
        accidents.stream()
                .filter(i -> username.equals(i.getReporterUsername()))
                .sorted(Comparator.comparing(Incident::getTimestamp,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(8)
                .forEach(i -> myReports.add(incidentRow(i)));

        List<Map<String, Object>> mySos = new ArrayList<>();
        sos.stream()
                .filter(s -> username.equals(s.getUsername()))
                .sorted(Comparator.comparing(SosRequest::getCreatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(5)
                .forEach(s -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", s.getId());
                    row.put("category", s.getCategory() != null ? s.getCategory().name() : null);
                    row.put("status", s.getStatus() != null ? s.getStatus().name() : null);
                    row.put("location", s.getLocation());
                    row.put("createdAt", format(s.getCreatedAt()));
                    mySos.add(row);
                });

        List<Map<String, Object>> myCases = new ArrayList<>();
        missing.stream()
                .filter(m -> username.equals(m.getReportedBy()))
                .sorted(Comparator.comparing(MissingPerson::getCreatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(5)
                .forEach(m -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", m.getId());
                    row.put("fullName", m.getFullName());
                    row.put("status", m.getStatus() != null ? m.getStatus().name() : null);
                    row.put("lastSeenLocation", m.getLastSeenLocation());
                    row.put("createdAt", format(m.getCreatedAt()));
                    myCases.add(row);
                });

        List<Map<String, Object>> helpQueue = new ArrayList<>();
        accidents.stream()
                .filter(i -> i.getStatus() == IncidentStatus.REPORTED)
                .sorted(Comparator.comparingDouble(Incident::getPriority).reversed())
                .limit(5)
                .forEach(i -> helpQueue.add(incidentRow(i)));

        List<Map<String, Object>> assigned = new ArrayList<>();
        if (role == Role.ADMIN || role == Role.RESPONSE_TEAM) {
            accidents.stream()
                    .filter(i -> i.getStatus() != IncidentStatus.RESOLVED && i.getAssignedTeamId() != null)
                    .sorted(Comparator.comparingDouble(Incident::getPriority).reversed())
                    .limit(5)
                    .forEach(i -> assigned.add(incidentRow(i)));
        }

        long activeIncidents = accidents.stream().filter(i -> i.getStatus() != IncidentStatus.RESOLVED).count();
        long pendingVerifications = accidents.stream().filter(i -> i.getStatus() == IncidentStatus.REPORTED).count();
        long openSos = sos.stream().filter(s -> s.getStatus() != null && s.getStatus().isOpen()).count();
        long openMissing = missing.stream().filter(m -> m.getStatus() != null && m.getStatus().isOpen()).count();
        long lowStock = itemRepository.findAll().stream().filter(InventoryItem::isLowStock).count();
        long teamsAvailable = teamRepository.findAll().stream().filter(ResponseTeam::isAvailable).count();

        Map<String, Object> counts = new LinkedHashMap<>();
        counts.put("activeIncidents", activeIncidents);
        counts.put("pendingVerifications", pendingVerifications);
        counts.put("openSos", openSos);
        counts.put("openMissing", openMissing);
        counts.put("lowStock", lowStock);
        counts.put("teamsAvailable", teamsAvailable);
        counts.put("myReports", myReports.size());
        counts.put("myOpenSos", mySos.stream().filter(r -> "SUBMITTED".equals(r.get("status"))
                || "ACKNOWLEDGED".equals(r.get("status")) || "DISPATCHED".equals(r.get("status"))).count());
        counts.put("myOpenCases", myCases.stream().filter(r -> "MISSING".equals(r.get("status"))
                || "SIGHTED".equals(r.get("status"))).count());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("username", username);
        out.put("role", role.name());
        out.put("trustScore", user.getTrustScore());
        out.put("counts", counts);
        out.put("myReports", myReports);
        out.put("mySos", mySos);
        out.put("myMissingCases", myCases);
        out.put("helpQueue", helpQueue);
        out.put("assignedIncidents", assigned);
        out.put("quickActions", quickActions(role));
        return out;
    }

    private Map<String, Object> incidentRow(Incident i) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", i.getId());
        row.put("disasterType", i.getDisasterType() != null ? i.getDisasterType().name() : null);
        row.put("location", i.getLocation());
        row.put("severity", i.getSeverity() != null ? i.getSeverity().name() : null);
        row.put("status", i.getStatus() != null ? i.getStatus().name() : null);
        row.put("reportCount", i.getReportCount());
        row.put("assignedTeamId", i.getAssignedTeamId());
        row.put("reportedAt", format(i.getTimestamp()));
        return row;
    }

    private String format(java.time.LocalDateTime time) {
        return time != null ? time.format(TIME) : null;
    }

    private List<Map<String, Object>> quickActions(Role role) {
        List<Map<String, Object>> actions = new ArrayList<>();
        switch (role) {
            case CITIZEN -> {
                actions.add(action("🚨 Report an emergency", "/report-incident.html"));
                actions.add(action("🆘 Ask for help", "/sos.html"));
                action(actions, "🧭 Report a missing person", "/missing-persons.html");
                action(actions, "🏠 Find a shelter", "/shelters.html");
            }
            case VOLUNTEER -> {
                actions.add(action("✅ Confirm reports near you", "#help-queue"));
                actions.add(action("🧭 Search missing persons", "/missing-persons.html"));
                action(actions, "🚨 Report an emergency", "/report-incident.html");
                action(actions, "📨 My signals", "/volunteer-signals.html");
            }
            case RESPONSE_TEAM -> {
                actions.add(action("🆘 Open SOS queue", "/sos-queue.html"));
                actions.add(action("🎯 Dispatch board", "/dispatch.html"));
                action(actions, "📡 Team operations", "/team-ops.html");
                action(actions, "📦 Stock and hand-overs", "/inventory.html");
            }
            case ADMIN -> {
                actions.add(action("⚙️ Command center", "/admin.html"));
                actions.add(action("🆘 SOS queue", "/sos-queue.html"));
                action(actions, "📦 Inventory", "/inventory.html");
                action(actions, "📈 Analytics", "/analytics.html");
            }
            default -> { }
        }
        return actions;
    }

    private void action(List<Map<String, Object>> list, String label, String href) {
        list.add(action(label, href));
    }

    private Map<String, Object> action(String label, String href) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("label", label);
        map.put("href", href);
        return map;
    }
}
