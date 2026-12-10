package com.disaster.service;

import com.disaster.models.*;
import com.disaster.repository.*;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Read-only series for the analytics page: daily timelines, breakdown counts and
 * a small operational snapshot. Nothing here changes data.
 *
 * <p>Days are counted from today backwards. An incident counts as reported on the
 * day it was filed and as resolved on the day it was closed, so a case may appear
 * once in each series.</p>
 */
@Service
public class InsightsService {

    private final IncidentRepository incidentRepository;
    private final SosRequestRepository sosRepository;
    private final MissingPersonRepository missingPersonRepository;
    private final WarehouseRepository warehouseRepository;
    private final InventoryItemRepository itemRepository;
    private final StockDistributionRepository distributionRepository;
    private final ResponseTeamRepository teamRepository;
    private final AnalyticsService analyticsService;

    public InsightsService(IncidentRepository incidentRepository,
                           SosRequestRepository sosRepository,
                           MissingPersonRepository missingPersonRepository,
                           WarehouseRepository warehouseRepository,
                           InventoryItemRepository itemRepository,
                           StockDistributionRepository distributionRepository,
                           ResponseTeamRepository teamRepository,
                           AnalyticsService analyticsService) {
        this.incidentRepository = incidentRepository;
        this.sosRepository = sosRepository;
        this.missingPersonRepository = missingPersonRepository;
        this.warehouseRepository = warehouseRepository;
        this.itemRepository = itemRepository;
        this.distributionRepository = distributionRepository;
        this.teamRepository = teamRepository;
        this.analyticsService = analyticsService;
    }

    public Map<String, Object> insights(int days) {
        if (days < 1 || days > 90) {
            throw new IllegalArgumentException("Days must be between 1 and 90.");
        }
        LocalDate today = LocalDate.now();
        LocalDate first = today.minusDays(days - 1L);

        List<Incident> incidents = incidentRepository.findAll();
        List<SosRequest> sosRequests = sosRepository.findAll();
        List<MissingPerson> missing = missingPersonRepository.findAll();

        List<Map<String, Object>> incidentTimeline = new ArrayList<>();
        List<Map<String, Object>> sosTimeline = new ArrayList<>();
        for (int i = 0; i < days; i++) {
            LocalDate day = first.plusDays(i);
            incidentTimeline.add(Map.of(
                    "date", day.toString(),
                    "reported", countIncidentsOn(incidents, day, false),
                    "resolved", countIncidentsOn(incidents, day, true)));
            sosTimeline.add(Map.of(
                    "date", day.toString(),
                    "created", countSosOn(sosRequests, day, false),
                    "resolved", countSosOn(sosRequests, day, true)));
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("generatedAt", LocalDateTime.now().toString());
        payload.put("days", days);
        payload.put("incidentTimeline", incidentTimeline);
        payload.put("sosTimeline", sosTimeline);
        payload.put("incidents", incidentBlock(incidents));
        payload.put("sos", sosBlock(sosRequests));
        payload.put("missingPersons", missingBlock(missing));
        payload.put("teams", teamBlock());
        payload.put("inventory", inventoryBlock());
        return payload;
    }

    private Map<String, Object> incidentBlock(List<Incident> incidents) {
        Map<String, Integer> bySeverity = new LinkedHashMap<>();
        for (Severity s : Severity.values()) bySeverity.put(s.name(), 0);
        Map<String, Integer> byStatus = new LinkedHashMap<>();
        for (IncidentStatus s : IncidentStatus.values()) byStatus.put(s.name(), 0);

        int active = 0;
        int resolved = 0;
        for (Incident inc : incidents) {
            if (inc.getSeverity() != null) bySeverity.merge(inc.getSeverity().name(), 1, Integer::sum);
            if (inc.getStatus() != null) byStatus.merge(inc.getStatus().name(), 1, Integer::sum);
            if (inc.getStatus() == IncidentStatus.RESOLVED) resolved++;
            else active++;
        }
        Map<String, Integer> byType = new LinkedHashMap<>();
        analyticsService.getIncidentCountsByType().forEach((type, count) -> byType.put(type.name(), count));

        Map<String, Object> block = new LinkedHashMap<>();
        block.put("total", incidents.size());
        block.put("active", active);
        block.put("resolved", resolved);
        block.put("byType", byType);
        block.put("bySeverity", bySeverity);
        block.put("byStatus", byStatus);
        block.put("averageResponseMinutes", analyticsService.getAverageResponseTimeMinutes());
        return block;
    }

    private Map<String, Object> sosBlock(List<SosRequest> requests) {
        Map<String, Integer> byStatus = new LinkedHashMap<>();
        for (SosStatus s : SosStatus.values()) byStatus.put(s.name(), 0);
        Map<String, Integer> byCategory = new LinkedHashMap<>();
        for (SosCategory c : SosCategory.values()) byCategory.put(c.name(), 0);

        int open = 0;
        int resolved = 0;
        for (SosRequest r : requests) {
            if (r.getStatus() != null) byStatus.merge(r.getStatus().name(), 1, Integer::sum);
            if (r.getCategory() != null) byCategory.merge(r.getCategory().name(), 1, Integer::sum);
            if (r.getStatus() == SosStatus.RESOLVED) resolved++;
            if (r.getStatus() != null && r.getStatus().isOpen()) open++;
        }

        Map<String, Object> block = new LinkedHashMap<>();
        block.put("total", requests.size());
        block.put("open", open);
        block.put("resolved", resolved);
        block.put("byStatus", byStatus);
        block.put("byCategory", byCategory);
        return block;
    }

    private Map<String, Object> missingBlock(List<MissingPerson> cases) {
        Map<String, Integer> byStatus = new LinkedHashMap<>();
        for (MissingPersonStatus s : MissingPersonStatus.values()) byStatus.put(s.name(), 0);
        for (MissingPerson p : cases) {
            if (p.getStatus() != null) byStatus.merge(p.getStatus().name(), 1, Integer::sum);
        }
        Map<String, Object> block = new LinkedHashMap<>();
        block.put("total", cases.size());
        block.put("byStatus", byStatus);
        return block;
    }

    private Map<String, Object> teamBlock() {
        List<ResponseTeam> teams = teamRepository.findAll();
        long available = teams.stream().filter(ResponseTeam::isAvailable).count();
        Map<String, Object> block = new LinkedHashMap<>();
        block.put("total", teams.size());
        block.put("available", available);
        block.put("deployed", teams.size() - available);
        return block;
    }

    private Map<String, Object> inventoryBlock() {
        List<InventoryItem> items = itemRepository.findAll();
        long totalUnits = items.stream().mapToLong(InventoryItem::getQuantity).sum();
        long low = items.stream().filter(InventoryItem::isLowStock).count();
        long distributed = distributionRepository.findAll().stream()
                .mapToLong(StockDistribution::getQuantity).sum();
        List<Warehouse> warehouses = warehouseRepository.findAll();

        Map<String, Object> block = new LinkedHashMap<>();
        block.put("warehouses", warehouses.size());
        block.put("activeWarehouses", warehouses.stream().filter(Warehouse::isActive).count());
        block.put("stockLines", items.size());
        block.put("totalUnits", totalUnits);
        block.put("lowStock", low);
        block.put("distributedUnits", distributed);
        return block;
    }

    private int countIncidentsOn(List<Incident> incidents, LocalDate day, boolean resolved) {
        int count = 0;
        for (Incident inc : incidents) {
            LocalDateTime stamp = resolved ? inc.getResolvedTimestamp() : inc.getTimestamp();
            if (stamp != null && stamp.toLocalDate().equals(day)) count++;
        }
        return count;
    }

    private int countSosOn(List<SosRequest> requests, LocalDate day, boolean resolved) {
        int count = 0;
        for (SosRequest r : requests) {
            LocalDateTime stamp = resolved ? r.getResolvedAt() : r.getCreatedAt();
            if (stamp != null && stamp.toLocalDate().equals(day)) count++;
        }
        return count;
    }
}
