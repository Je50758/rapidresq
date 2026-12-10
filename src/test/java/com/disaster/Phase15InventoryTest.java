package com.disaster;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 9: warehouses, stock lines and distribution records.
 */
@SpringBootTest
@AutoConfigureMockMvc
class Phase15InventoryTest {

    private static final String ADMIN = "token-admin-123";
    private static final String TEAM = "token-team-123";
    private static final String CITIZEN = "token-citizen-123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private Map<String, Object> warehousePayload(String name) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", name);
        body.put("address", "Test Depot Road, Dhaka");
        body.put("latitude", 23.8000);
        body.put("longitude", 90.3700);
        body.put("contactNumber", "+8801711000000");
        return body;
    }

    private Map<String, Object> itemPayload(String name, int quantity, int reorderLevel) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", name);
        body.put("category", "FOOD");
        body.put("unit", "kg");
        body.put("quantity", quantity);
        body.put("reorderLevel", reorderLevel);
        return body;
    }

    private String createWarehouse(String name) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/inventory/warehouses")
                        .header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(warehousePayload(name))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asText();
    }

    private String createItem(String warehouseId, String name, int quantity, int reorder) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/inventory/warehouses/" + warehouseId + "/items")
                        .header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(itemPayload(name, quantity, reorder))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asText();
    }

    @Test
    @DisplayName("Inventory: staff only, and the seeded warehouses are visible")
    void inventoryIsStaffOnly() throws Exception {
        mockMvc.perform(get("/api/inventory/summary"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/inventory/summary").header("Authorization", CITIZEN))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/inventory/summary").header("Authorization", TEAM))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.warehouseCount", greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.lowStockCount", greaterThanOrEqualTo(1)));

        mockMvc.perform(get("/api/inventory/warehouses").header("Authorization", TEAM))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").exists());
        mockMvc.perform(get("/api/inventory/warehouses").header("Authorization", CITIZEN))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/inventory/warehouses/WH-NOPE").header("Authorization", ADMIN))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Inventory: an administrator can add a warehouse and a stock line")
    void warehouseAndItemCreation() throws Exception {
        String name = "Test Warehouse " + System.nanoTime();
        String id = createWarehouse(name);
        assertTrue(id.startsWith("WH-"));

        mockMvc.perform(post("/api/inventory/warehouses")
                        .header("Authorization", CITIZEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(warehousePayload("Denied Depot"))))
                .andExpect(status().isForbidden());

        String itemId = createItem(id, "Test Rice", 100, 20);
        mockMvc.perform(get("/api/inventory/warehouses/" + id + "/items")
                        .header("Authorization", ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id", is(itemId)))
                .andExpect(jsonPath("$[0].quantity", is(100)))
                .andExpect(jsonPath("$[0].lowStock", is(false)));

        mockMvc.perform(get("/api/inventory/warehouses/" + id)
                        .header("Authorization", ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itemCount", is(1)));

        Map<String, Object> bad = itemPayload("Bad Item", 5, 1);
        bad.put("category", "GOLD");
        mockMvc.perform(post("/api/inventory/warehouses/" + id + "/items")
                        .header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(bad)))
                .andExpect(status().isBadRequest());

        Map<String, Object> negative = itemPayload("Negative Item", -1, 1);
        mockMvc.perform(post("/api/inventory/warehouses/" + id + "/items")
                        .header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(negative)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Stock: a delivery adds units, a correction removes them, and stock cannot go below zero")
    void stockAdjustment() throws Exception {
        String wh = createWarehouse("Stock Depot " + System.nanoTime());
        String item = createItem(wh, "Water Jerrycan", 10, 5);

        mockMvc.perform(patch("/api/inventory/items/" + item + "/stock")
                        .header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"delta\":100,\"note\":\"Delivery\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity", is(110)));

        mockMvc.perform(patch("/api/inventory/items/" + item + "/stock")
                        .header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"delta\":-60,\"note\":\"Stock take\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity", is(50)));

        mockMvc.perform(patch("/api/inventory/items/" + item + "/stock")
                        .header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"delta\":0}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/inventory/items/" + item + "/stock")
                        .header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"delta\":-51}"))
                .andExpect(status().isConflict());

        mockMvc.perform(patch("/api/inventory/items/" + item + "/stock")
                        .header("Authorization", TEAM)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"delta\":5}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Distribution: goods leave stock once, with recipient, actor and history")
    void distributionRecordsAndDecrements() throws Exception {
        String wh = createWarehouse("Distribution Depot " + System.nanoTime());
        String item = createItem(wh, "Rice Bag", 20, 5);

        MvcResult res = mockMvc.perform(post("/api/inventory/distributions")
                        .header("Authorization", TEAM)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "itemId", item,
                                "quantity", 5,
                                "recipient", "Ward 4 families",
                                "location", "Mirpur, Dhaka",
                                "note", "Flood round 1"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.quantity", is(5)))
                .andExpect(jsonPath("$.recipient", is("Ward 4 families")))
                .andExpect(jsonPath("$.distributedBy", is("team1")))
                .andExpect(jsonPath("$.warehouseName").exists())
                .andReturn();
        assertTrue(objectMapper.readTree(res.getResponse().getContentAsString())
                .get("id").asText().startsWith("DIS-"));

        mockMvc.perform(get("/api/inventory/warehouses/" + wh + "/items")
                        .header("Authorization", ADMIN))
                .andExpect(jsonPath("$[0].quantity", is(15)));

        mockMvc.perform(get("/api/inventory/distributions")
                        .param("warehouseId", wh)
                        .header("Authorization", ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].itemName", is("Rice Bag")))
                .andExpect(jsonPath("$[0].quantity", is(5)));

        mockMvc.perform(post("/api/inventory/distributions")
                        .header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "itemId", item, "quantity", 100, "recipient", "Too many"))))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/inventory/distributions")
                        .header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "itemId", item, "quantity", 0, "recipient", "Nobody"))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/inventory/distributions")
                        .header("Authorization", CITIZEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "itemId", item, "quantity", 1, "recipient", "Denied"))))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Stock: a line at or below its reorder level appears in the low-stock list")
    void lowStockList() throws Exception {
        String wh = createWarehouse("Low Stock Depot " + System.nanoTime());
        String lowItem = createItem(wh, "Blanket", 5, 10);
        createItem(wh, "Soap", 900, 100);

        JsonNode rows = objectMapper.readTree(mockMvc.perform(get("/api/inventory/items/low-stock")
                        .header("Authorization", ADMIN))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());

        boolean found = false;
        int soapMatches = 0;
        for (JsonNode row : rows) {
            if (lowItem.equals(row.get("id").asText())) found = true;
            if (row.get("category").asText().equals("OTHER") && row.get("id").asText().equals(lowItem)) soapMatches++;
        }
        assertTrue(found, "The low stock line must be listed");
        assertTrue(soapMatches == 0, "A line above its reorder level must not be listed");
    }

    @Test
    @DisplayName("Inventory: an inactive warehouse accepts no new stock and sends no goods")
    void inactiveWarehouseIsLocked() throws Exception {
        String wh = createWarehouse("Closed Depot " + System.nanoTime());
        String item = createItem(wh, "Medicine Box", 30, 5);

        mockMvc.perform(patch("/api/inventory/warehouses/" + wh + "/active")
                        .header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active", is(false)));

        mockMvc.perform(post("/api/inventory/warehouses/" + wh + "/items")
                        .header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(itemPayload("New Item", 5, 1))))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/inventory/distributions")
                        .header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "itemId", item, "quantity", 1, "recipient", "Blocked"))))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/inventory/warehouses")
                        .param("includeInactive", "true")
                        .header("Authorization", ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '" + wh + "')].active", is(java.util.List.of(false))));
    }
}
