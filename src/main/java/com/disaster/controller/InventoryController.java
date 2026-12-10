package com.disaster.controller;

import com.disaster.dto.*;
import com.disaster.models.Role;
import com.disaster.models.User;
import com.disaster.service.InventoryService;
import com.disaster.service.TokenAuthService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Relief inventory: warehouses, stock lines and distribution records.
 * Every route is for staff. Only an administrator changes warehouses and stock.
 */
@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

    private final InventoryService inventoryService;
    private final TokenAuthService tokenAuthService;

    @Autowired
    public InventoryController(InventoryService inventoryService, TokenAuthService tokenAuthService) {
        this.inventoryService = inventoryService;
        this.tokenAuthService = tokenAuthService;
    }

    @GetMapping("/summary")
    public ResponseEntity<InventorySummaryDto> summary(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        requireStaff(authHeader);
        return ResponseEntity.ok(inventoryService.summary());
    }

    @GetMapping("/warehouses")
    public ResponseEntity<List<WarehouseDto>> warehouses(
            @RequestParam(defaultValue = "false") boolean includeInactive,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        requireStaff(authHeader);
        return ResponseEntity.ok(inventoryService.listWarehouses(includeInactive));
    }

    @GetMapping("/warehouses/{id}")
    public ResponseEntity<WarehouseDto> warehouse(
            @PathVariable String id,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        requireStaff(authHeader);
        return ResponseEntity.ok(inventoryService.getWarehouse(id));
    }

    @PostMapping("/warehouses")
    public ResponseEntity<WarehouseDto> createWarehouse(
            @Valid @RequestBody WarehouseRequest request,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        tokenAuthService.requireRole(authHeader, Role.ADMIN);
        return new ResponseEntity<>(inventoryService.createWarehouse(request), HttpStatus.CREATED);
    }

    @PutMapping("/warehouses/{id}")
    public ResponseEntity<WarehouseDto> updateWarehouse(
            @PathVariable String id,
            @Valid @RequestBody WarehouseRequest request,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        tokenAuthService.requireRole(authHeader, Role.ADMIN);
        return ResponseEntity.ok(inventoryService.updateWarehouse(id, request));
    }

    @PatchMapping("/warehouses/{id}/active")
    public ResponseEntity<WarehouseDto> setWarehouseActive(
            @PathVariable String id,
            @RequestBody Map<String, Boolean> body,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        tokenAuthService.requireRole(authHeader, Role.ADMIN);
        Boolean active = body.get("active");
        if (active == null) {
            throw new IllegalArgumentException("Field 'active' is required.");
        }
        return ResponseEntity.ok(inventoryService.setWarehouseActive(id, active));
    }

    @GetMapping("/warehouses/{id}/items")
    public ResponseEntity<List<InventoryItemDto>> items(
            @PathVariable String id,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        requireStaff(authHeader);
        inventoryService.getWarehouse(id);
        return ResponseEntity.ok(inventoryService.listItems(id));
    }

    @PostMapping("/warehouses/{id}/items")
    public ResponseEntity<InventoryItemDto> createItem(
            @PathVariable String id,
            @Valid @RequestBody InventoryItemRequest request,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        tokenAuthService.requireRole(authHeader, Role.ADMIN);
        return new ResponseEntity<>(inventoryService.createItem(id, request), HttpStatus.CREATED);
    }

    @PatchMapping("/items/{id}/stock")
    public ResponseEntity<InventoryItemDto> adjustStock(
            @PathVariable String id,
            @Valid @RequestBody StockAdjustRequest request,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        tokenAuthService.requireRole(authHeader, Role.ADMIN);
        return ResponseEntity.ok(inventoryService.adjustStock(id, request));
    }

    @GetMapping("/items/low-stock")
    public ResponseEntity<List<InventoryItemDto>> lowStock(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        requireStaff(authHeader);
        return ResponseEntity.ok(inventoryService.lowStock());
    }

    @PostMapping("/distributions")
    public ResponseEntity<DistributionDto> distribute(
            @Valid @RequestBody DistributionRequest request,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        User actor = requireStaff(authHeader);
        return new ResponseEntity<>(inventoryService.distribute(request, actor.getUsername()), HttpStatus.CREATED);
    }

    @GetMapping("/distributions")
    public ResponseEntity<List<DistributionDto>> distributions(
            @RequestParam(required = false) String warehouseId,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        requireStaff(authHeader);
        return ResponseEntity.ok(inventoryService.listDistributions(warehouseId));
    }

    private User requireStaff(String authHeader) {
        User user = tokenAuthService.requireUser(authHeader);
        if (user.getRole() != Role.ADMIN && user.getRole() != Role.RESPONSE_TEAM) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Access Denied: administrators and response teams can use inventory.");
        }
        return user;
    }
}
