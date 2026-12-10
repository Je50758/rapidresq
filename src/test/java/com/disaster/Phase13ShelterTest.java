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
 * Phase 7: public shelter and hospital finder, plus staff editing.
 */
@SpringBootTest
@AutoConfigureMockMvc
class Phase13ShelterTest {

    private static final String ADMIN = "token-admin-123";
    private static final String CITIZEN = "token-citizen-123";
    private static final String TEAM = "token-team-123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private JsonNode list(String query) throws Exception {
        MvcResult res = mockMvc.perform(get("/api/safe-locations" + query))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString());
    }

    private Map<String, Object> validPayload(String name) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", name);
        body.put("address", "Test Road, Dhaka");
        body.put("type", "SHELTER");
        body.put("latitude", 23.7500);
        body.put("longitude", 90.3900);
        body.put("capacityPersons", 450);
        body.put("contactNumber", "+8801700000000");
        body.put("hasWaterSupply", true);
        body.put("hasMedicalPoint", false);
        return body;
    }

    @Test
    @DisplayName("Finder: public list, type filter, text search and capacity filter work")
    void publicFiltersWork() throws Exception {
        JsonNode all = list("");
        assertTrue(all.size() >= 6, "Seeded facilities must be visible without a session");
        assertTrue(all.get(0).has("typeLabel"), "Each facility should carry a readable type label");

        for (JsonNode n : list("?type=HOSPITAL")) {
            assertEquals("HOSPITAL", n.get("type").asText());
        }
        boolean foundDhakaMedical = false;
        for (JsonNode n : all) {
            if ("SAFE-04".equals(n.get("locationId").asText())) foundDhakaMedical = true;
        }
        assertTrue(foundDhakaMedical, "The seeded hospital must be in the list");

        assertTrue(list("?q=mohakhali").size() >= 1, "Search must match name or address");
        for (JsonNode n : list("?minCapacity=1000")) {
            assertTrue(n.get("capacityPersons").asInt() >= 1000);
        }

        mockMvc.perform(get("/api/safe-locations?type=CASTLE"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Finder: a location sorts results by distance and honours the radius")
    void distanceOrderAndRadius() throws Exception {
        JsonNode rows = list("?lat=23.7806&lon=90.4055&radiusKm=3");
        assertTrue(rows.size() >= 1, "At least one facility should be within 3 km of Mohakhali");

        double previous = -1;
        for (JsonNode n : rows) {
            assertTrue(n.hasNonNull("distanceKm"), "Distance must be present when a point is given");
            double distance = n.get("distanceKm").asDouble();
            assertTrue(distance <= 3.0, "Radius filter must exclude far facilities");
            assertTrue(distance >= previous, "Results must be nearest first");
            previous = distance;
        }
    }

    @Test
    @DisplayName("Staff: only an administrator can add or change a facility")
    void editingNeedsAdmin() throws Exception {
        String name = "Test Shelter " + System.nanoTime();
        String json = objectMapper.writeValueAsString(validPayload(name));

        mockMvc.perform(post("/api/safe-locations")
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/safe-locations")
                        .header("Authorization", CITIZEN)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isForbidden());

        MvcResult created = mockMvc.perform(post("/api/safe-locations")
                        .header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name", is(name)))
                .andExpect(jsonPath("$.active", is(true)))
                .andExpect(jsonPath("$.capacityPersons", is(450)))
                .andReturn();
        String id = objectMapper.readTree(created.getResponse().getContentAsString())
                .get("locationId").asText();
        assertTrue(id.startsWith("SAFE-"), "Staff-created facilities get a SAFE id");

        mockMvc.perform(get("/api/safe-locations/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is(name)));

        Map<String, Object> update = validPayload(name + " Updated");
        update.put("capacityPersons", 800);
        mockMvc.perform(put("/api/safe-locations/" + id)
                        .header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is(name + " Updated")))
                .andExpect(jsonPath("$.capacityPersons", is(800)));

        MvcResult search = mockMvc.perform(get("/api/safe-locations").param("q", name + " Updated"))
                .andExpect(status().isOk())
                .andReturn();
        int matches = 0;
        for (JsonNode n : objectMapper.readTree(search.getResponse().getContentAsString())) {
            if (id.equals(n.get("locationId").asText())) matches++;
        }
        assertEquals(1, matches, "Updated facility must appear in the public search");

        mockMvc.perform(put("/api/safe-locations/SAFE-NOPE")
                        .header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Staff: bad coordinates, a negative capacity or a missing name are rejected")
    void validationRejectsBadFacility() throws Exception {
        Map<String, Object> negative = validPayload("Bad Capacity");
        negative.put("capacityPersons", -5);
        mockMvc.perform(post("/api/safe-locations")
                        .header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(negative)))
                .andExpect(status().isBadRequest());

        Map<String, Object> wrongLat = validPayload("Bad Latitude");
        wrongLat.put("latitude", 120.0);
        mockMvc.perform(post("/api/safe-locations")
                        .header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(wrongLat)))
                .andExpect(status().isBadRequest());

        Map<String, Object> noName = validPayload("");
        mockMvc.perform(post("/api/safe-locations")
                        .header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(noName)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Staff: hiding a facility removes it from the public finder, not from the staff list")
    void hidingControlsPublicVisibility() throws Exception {
        try {
            mockMvc.perform(patch("/api/safe-locations/SAFE-06/active")
                            .header("Authorization", ADMIN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"active\":false}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.active", is(false)));

            for (JsonNode n : list("")) {
                assertFalse("SAFE-06".equals(n.get("locationId").asText()),
                        "A hidden facility must leave the public list");
            }
            mockMvc.perform(get("/api/safe-locations/SAFE-06"))
                    .andExpect(status().isNotFound());
            mockMvc.perform(get("/api/safe-locations/admin/all")
                            .header("Authorization", ADMIN))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.locationId == 'SAFE-06')].active", is(java.util.List.of(false))));

            mockMvc.perform(patch("/api/safe-locations/SAFE-06/active")
                            .header("Authorization", CITIZEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"active\":true}"))
                    .andExpect(status().isForbidden());
        } finally {
            mockMvc.perform(patch("/api/safe-locations/SAFE-06/active")
                    .header("Authorization", ADMIN)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"active\":true}"));
        }

        mockMvc.perform(get("/api/safe-locations/SAFE-06"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active", is(true)));
        mockMvc.perform(get("/api/safe-locations/admin/all")
                        .header("Authorization", TEAM))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/safe-locations/admin/all"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/safe-locations?minCapacity=1000"))
                .andExpect(jsonPath("$.length()", greaterThanOrEqualTo(0)));
    }
}
