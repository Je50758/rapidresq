package com.disaster.service;

import com.disaster.dto.*;
import com.disaster.exceptions.ResourceNotFoundException;
import com.disaster.models.InventoryItem;
import com.disaster.models.StockDistribution;
import com.disaster.models.Warehouse;
import com.disaster.repository.InventoryItemRepository;
import com.disaster.repository.StockDistributionRepository;
import com.disaster.repository.WarehouseRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Warehouse, stock and distribution records.
 *
 * <p>Stock only leaves through a distribution row, and a distribution cannot take
 * more than a line holds. Adding stock uses a signed delta so a stock take can
 * correct a count without a special route.</p>
 */
@Service
public class InventoryService {

    private final WarehouseRepository warehouseRepository;
    private final InventoryItemRepository itemRepository;
    private final StockDistributionRepository distributionRepository;

    public InventoryService(WarehouseRepository warehouseRepository,
                            InventoryItemRepository itemRepository,
                            StockDistributionRepository distributionRepository) {
        this.warehouseRepository = warehouseRepository;
        this.itemRepository = itemRepository;
        this.distributionRepository = distributionRepository;
    }

    // --- Warehouses ---

    public List<WarehouseDto> listWarehouses(boolean includeInactive) {
        List<Warehouse> rows = includeInactive
                ? warehouseRepository.findAllByOrderByNameAsc()
                : warehouseRepository.findByActiveTrueOrderByNameAsc();
        List<WarehouseDto> result = new ArrayList<>();
        for (Warehouse w : rows) {
            List<InventoryItem> items = itemRepository.findByWarehouseIdOrderByNameAsc(w.getId());
            int low = (int) items.stream().filter(InventoryItem::isLowStock).count();
            result.add(WarehouseDto.from(w, items.size(), low));
        }
        return result;
    }

    public WarehouseDto getWarehouse(String id) {
        Warehouse w = findWarehouse(id);
        List<InventoryItem> items = itemRepository.findByWarehouseIdOrderByNameAsc(id);
        int low = (int) items.stream().filter(InventoryItem::isLowStock).count();
        return WarehouseDto.from(w, items.size(), low);
    }

    public WarehouseDto createWarehouse(WarehouseRequest request) {
        Warehouse w = new Warehouse();
        w.setId(nextId(warehouseRepository.findAll().stream().map(Warehouse::getId).toList(), "WH-"));
        apply(w, request);
        w.setActive(request.getActive() == null || request.getActive());
        return WarehouseDto.from(warehouseRepository.save(w), 0, 0);
    }

    public WarehouseDto updateWarehouse(String id, WarehouseRequest request) {
        Warehouse w = findWarehouse(id);
        apply(w, request);
        if (request.getActive() != null) w.setActive(request.getActive());
        List<InventoryItem> items = itemRepository.findByWarehouseIdOrderByNameAsc(id);
        int low = (int) items.stream().filter(InventoryItem::isLowStock).count();
        return WarehouseDto.from(warehouseRepository.save(w), items.size(), low);
    }

    public WarehouseDto setWarehouseActive(String id, boolean active) {
        Warehouse w = findWarehouse(id);
        w.setActive(active);
        List<InventoryItem> items = itemRepository.findByWarehouseIdOrderByNameAsc(id);
        int low = (int) items.stream().filter(InventoryItem::isLowStock).count();
        return WarehouseDto.from(warehouseRepository.save(w), items.size(), low);
    }

    // --- Stock ---

    public List<InventoryItemDto> listItems(String warehouseId) {
        List<InventoryItem> rows = warehouseId != null && !warehouseId.isBlank()
                ? itemRepository.findByWarehouseIdOrderByNameAsc(warehouseId)
                : itemRepository.findAllByOrderByNameAsc();
        return rows.stream().map(InventoryItemDto::from).toList();
    }

    public InventoryItemDto createItem(String warehouseId, InventoryItemRequest request) {
        Warehouse w = findWarehouse(warehouseId);
        if (!w.isActive()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This warehouse is inactive. Publish it before adding stock.");
        }
        InventoryItem item = new InventoryItem();
        item.setId(nextId(itemRepository.findAll().stream().map(InventoryItem::getId).toList(), "ITM-"));
        item.setWarehouseId(warehouseId);
        item.setName(request.getName().trim());
        item.setCategory(request.getCategory());
        item.setUnit(request.getUnit().trim());
        item.setQuantity(request.getQuantity());
        item.setReorderLevel(request.getReorderLevel());
        item.setUpdatedAt(LocalDateTime.now());
        return InventoryItemDto.from(itemRepository.save(item));
    }

    /** Positive delta = delivery, negative delta = correction. */
    public InventoryItemDto adjustStock(String itemId, StockAdjustRequest request) {
        if (request.getDelta() == null || request.getDelta() == 0) {
            throw new IllegalArgumentException("Field 'delta' is required and cannot be zero.");
        }
        InventoryItem item = findItem(itemId);
        long next = (long) item.getQuantity() + request.getDelta();
        if (next < 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Stock cannot go below zero. " + item.getName() + " holds " + item.getQuantity() + " " + item.getUnit() + ".");
        }
        if (next > 100000000) {
            throw new IllegalArgumentException("Stock cannot exceed 100,000,000 units.");
        }
        item.setQuantity((int) next);
        item.setUpdatedAt(LocalDateTime.now());
        return InventoryItemDto.from(itemRepository.save(item));
    }

    public List<InventoryItemDto> lowStock() {
        List<InventoryItemDto> result = new ArrayList<>();
        for (InventoryItem item : itemRepository.findAllByOrderByNameAsc()) {
            if (item.isLowStock()) result.add(InventoryItemDto.from(item));
        }
        return result;
    }

    // --- Distribution ---

    @Transactional
    public DistributionDto distribute(DistributionRequest request, String actorUsername) {
        InventoryItem item = findItem(request.getItemId());
        Warehouse warehouse = findWarehouse(item.getWarehouseId());

        if (!warehouse.isActive()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This warehouse is inactive. No goods can leave it.");
        }
        if (request.getQuantity() > item.getQuantity()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Not enough " + item.getName() + ". Available: " + item.getQuantity() + " " + item.getUnit() + ".");
        }

        item.setQuantity(item.getQuantity() - request.getQuantity());
        item.setUpdatedAt(LocalDateTime.now());
        itemRepository.save(item);

        StockDistribution record = new StockDistribution();
        record.setId(nextId(distributionRepository.findAll().stream().map(StockDistribution::getId).toList(), "DIS-"));
        record.setWarehouseId(warehouse.getId());
        record.setWarehouseName(warehouse.getName());
        record.setItemId(item.getId());
        record.setItemName(item.getName());
        record.setQuantity(request.getQuantity());
        record.setRecipient(request.getRecipient().trim());
        record.setLocation(trim(request.getLocation()));
        record.setDistributedBy(actorUsername);
        record.setNote(trim(request.getNote()));
        record.setDistributedAt(LocalDateTime.now());
        return DistributionDto.from(distributionRepository.save(record));
    }

    public List<DistributionDto> listDistributions(String warehouseId) {
        List<StockDistribution> rows = warehouseId != null && !warehouseId.isBlank()
                ? distributionRepository.findByWarehouseIdOrderByDistributedAtDesc(warehouseId)
                : distributionRepository.findAllByOrderByDistributedAtDesc();
        return rows.stream().map(DistributionDto::from).toList();
    }

    // --- Summary ---

    public InventorySummaryDto summary() {
        List<Warehouse> warehouses = warehouseRepository.findAllByOrderByNameAsc();
        List<InventoryItem> items = itemRepository.findAllByOrderByNameAsc();

        long totalUnits = 0;
        int low = 0;
        Map<String, Long> byCategory = new LinkedHashMap<>();
        for (InventoryItem.Category category : InventoryItem.Category.values()) {
            byCategory.put(category.name(), 0L);
        }
        for (InventoryItem item : items) {
            totalUnits += item.getQuantity();
            if (item.isLowStock()) low++;
            String key = item.getCategory() != null ? item.getCategory().name() : "OTHER";
            byCategory.merge(key, (long) item.getQuantity(), Long::sum);
        }

        long distributed = distributionRepository.findAll().stream()
                .mapToLong(StockDistribution::getQuantity).sum();
        int active = (int) warehouses.stream().filter(Warehouse::isActive).count();

        return new InventorySummaryDto(warehouses.size(), active, items.size(), totalUnits, low,
                distributed, byCategory);
    }

    // --- Helpers ---

    private void apply(Warehouse w, WarehouseRequest request) {
        w.setName(request.getName().trim());
        w.setAddress(request.getAddress().trim());
        w.setLatitude(request.getLatitude() != null ? request.getLatitude() : 0);
        w.setLongitude(request.getLongitude() != null ? request.getLongitude() : 0);
        w.setContactNumber(trim(request.getContactNumber()));
        if (w.getCreatedAt() == null) w.setCreatedAt(LocalDateTime.now());
    }

    private Warehouse findWarehouse(String id) {
        return warehouseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse " + id + " was not found."));
    }

    private InventoryItem findItem(String id) {
        return itemRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Stock item " + id + " was not found."));
    }

    private static String nextId(List<String> ids, String prefix) {
        int max = 0;
        for (String id : ids) {
            if (id != null && id.startsWith(prefix)) {
                try {
                    max = Math.max(max, Integer.parseInt(id.substring(prefix.length())));
                } catch (NumberFormatException ignored) {
                    // A custom id does not block numbering.
                }
            }
        }
        return String.format(Locale.ROOT, "%s%02d", prefix, max + 1);
    }

    private static String trim(String value) {
        return value != null ? value.trim() : null;
    }
}
