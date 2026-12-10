package com.disaster.service;

import com.disaster.dto.IncidentSummaryDto;
import com.disaster.dto.PageResponse;
import com.disaster.models.DisasterType;
import com.disaster.models.Incident;
import com.disaster.models.IncidentStatus;
import com.disaster.models.Severity;
import com.disaster.repository.IncidentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Read-only search module: filter, sort and page incidents, then map the slice to
 * public-safe summaries with AI scores. Keeps list endpoints out of the core service.
 *
 * <p>The dataset for this competition build is small, so filtering happens in memory
 * over the repository rows. The API contract (page/size/total) stays the same when the
 * implementation moves to database paging later.</p>
 */
@Service
public class IncidentSearchService {

    public static final int MAX_PAGE_SIZE = 100;

    private final IncidentRepository incidentRepository;
    private final GeoService geoService;
    private final AiVerificationService aiVerificationService;

    @Autowired
    public IncidentSearchService(IncidentRepository incidentRepository,
                                 GeoService geoService,
                                 AiVerificationService aiVerificationService) {
        this.incidentRepository = incidentRepository;
        this.geoService = geoService;
        this.aiVerificationService = aiVerificationService;
    }

    public PageResponse<IncidentSummaryDto> search(int page, int size, String type, String severity,
                                                   String status, String query, String sort) {
        if (page < 0) {
            throw new IllegalArgumentException("page must be 0 or greater.");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }

        DisasterType typeFilter = parseType(type);
        Severity severityFilter = parseSeverity(severity);
        IncidentStatus statusFilter = parseStatus(status);
        String needle = query == null ? null : query.trim().toLowerCase(Locale.ROOT);

        List<Incident> filtered = new ArrayList<>();
        for (Incident inc : incidentRepository.findAll()) {
            if (typeFilter != null && inc.getDisasterType() != typeFilter) continue;
            if (severityFilter != null && inc.getSeverity() != severityFilter) continue;
            if (statusFilter != null && inc.getStatus() != statusFilter) continue;
            if (needle != null && !needle.isEmpty() && !matches(inc, needle)) continue;
            filtered.add(inc);
        }

        String[] sortParts = parseSort(sort);
        Comparator<Incident> comparator = comparatorFor(sortParts[0]);
        if ("asc".equals(sortParts[1])) {
            comparator = comparator.reversed();
        }
        filtered.sort(comparator);

        long total = filtered.size();
        int from = Math.min(page * size, filtered.size());
        int to = Math.min(from + size, filtered.size());
        List<IncidentSummaryDto> items = new ArrayList<>();
        for (Incident inc : filtered.subList(from, to)) {
            double[] pos = geoService.resolve(inc.getLocation(), inc.getLatitude(), inc.getLongitude());
            Map<String, Object> ai = aiVerificationService.summary(inc);
            items.add(IncidentSummaryDto.from(inc, pos[0], pos[1],
                    geoService.isValid(inc.getLatitude(), inc.getLongitude()),
                    (Integer) ai.get("aiScore"), String.valueOf(ai.get("aiVerdict"))));
        }
        String sortLabel = sortParts[0] + "," + sortParts[1];
        return new PageResponse<>(items, page, size, total, sortLabel);
    }

    private boolean matches(Incident inc, String needle) {
        return contains(inc.getId(), needle)
                || contains(inc.getLocation(), needle)
                || contains(inc.getDescription(), needle);
    }

    private boolean contains(String value, String needle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
    }

    /** Natural direction is descending; "asc" reverses it. */
    private Comparator<Incident> comparatorFor(String field) {
        return switch (field) {
            case "reportedAt" -> Comparator.comparing(
                    (Incident i) -> i.getTimestamp() != null ? i.getTimestamp() : LocalDateTime.MIN).reversed();
            case "severity" -> Comparator.comparingInt(
                    (Incident i) -> i.getSeverity() != null ? i.getSeverity().ordinal() : 0).reversed();
            case "id" -> Comparator.comparing(Incident::getId).reversed();
            default -> Comparator.comparingDouble(Incident::getPriority).reversed();
        };
    }

    private String[] parseSort(String sort) {
        String raw = sort == null || sort.isBlank() ? "priority,desc" : sort.trim();
        String[] parts = raw.split(",");
        String field = parts[0].trim();
        if (!List.of("priority", "reportedAt", "severity", "id").contains(field)) {
            throw new IllegalArgumentException("sort field must be one of: priority, reportedAt, severity, id.");
        }
        String direction = parts.length > 1 ? parts[1].trim().toLowerCase(Locale.ROOT) : "desc";
        if (!direction.equals("asc") && !direction.equals("desc")) {
            throw new IllegalArgumentException("sort direction must be asc or desc.");
        }
        return new String[]{field, direction};
    }

    private DisasterType parseType(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return DisasterType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown disaster type: " + raw);
        }
    }

    private Severity parseSeverity(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return Severity.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown severity: " + raw);
        }
    }

    private IncidentStatus parseStatus(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return IncidentStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown status: " + raw);
        }
    }
}
