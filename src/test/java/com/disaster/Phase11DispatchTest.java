package com.disaster;

import com.disaster.dto.IncidentReportDto;
import com.disaster.models.DisasterType;
import com.disaster.models.Severity;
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

import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 5: weighted, explainable dispatch ranking and dispatch through it.
 */
@SpringBootTest
@AutoConfigureMockMvc
class Phase11DispatchTest {

    private static final String CITIZEN = "token-citizen-123";
    private static final String ADMIN = "token-admin-123";
    private static final String TEAM = "token-team-123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String createFire(double lat, double lon) throws Exception {
        IncidentReportDto dto = new IncidentReportDto();
        dto.setDisasterType(DisasterType.FIRE);
        dto.setLocation("Dispatch Test Zone " + System.nanoTime());
        dto.setInjuredCount(2);
        dto.setSeverity(Severity.HIGH);
        dto.setFireAlarmLevel(3);
        dto.setLatitude(lat);
        dto.setLongitude(lon);

        MvcResult created = mockMvc.perform(post("/api/incidents")
                        .header("Authorization", CITIZEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asText();
    }

    private JsonNode recommendations(String incidentId, String token) throws Exception {
        MvcResult res = mockMvc.perform(get("/api/incidents/" + incidentId + "/dispatch-recommendations")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString());
    }

    @Test
    @DisplayName("Dispatch: recommendations are staff-only")
    void recommendationsAreStaffOnly() throws Exception {
        mockMvc.perform(get("/api/incidents/INC-101/dispatch-recommendations"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/incidents/INC-101/dispatch-recommendations")
                        .header("Authorization", CITIZEN))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/incidents/INC-NOPE/dispatch-recommendations")
                        .header("Authorization", ADMIN))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Dispatch: every unit gets a score, breakdown and reasons")
    void rankingHasExplainableParts() throws Exception {
        String id = createFire(23.8103, 90.4125);
        mockMvc.perform(get("/api/incidents/" + id + "/dispatch-recommendations")
                        .header("Authorization", ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.incidentId", is(id)))
                .andExpect(jsonPath("$.weights.distance", is(0.4)))
                .andExpect(jsonPath("$.weights.capability", is(0.3)))
                .andExpect(jsonPath("$.recommendations.length()", greaterThan(0)))
                .andExpect(jsonPath("$.recommendations[0].eligible", is(true)))
                .andExpect(jsonPath("$.recommendations[0].score", greaterThan(0.0)))
                .andExpect(jsonPath("$.recommendations[0].reasons.length()", greaterThan(0)))
                .andExpect(jsonPath("$.recommendations[0].breakdown.distance").exists())
                .andExpect(jsonPath("$.recommendations[0].breakdown.readiness").exists());
    }

    @Test
    @DisplayName("Dispatch: eligible units rank above ineligible ones, by score")
    void rankingOrderIsDeterministic() throws Exception {
        String id = createFire(23.7806, 90.4055);
        JsonNode body = recommendations(id, ADMIN);
        List<Boolean> eligibility = new ArrayList<>();
        List<Double> scores = new ArrayList<>();
        body.get("recommendations").forEach(r -> {
            eligibility.add(r.get("eligible").asBoolean());
            scores.add(r.get("score").asDouble());
        });

        int firstIneligible = eligibility.indexOf(false);
        if (firstIneligible >= 0) {
            for (int i = firstIneligible; i < eligibility.size(); i++) {
                assertFalse(eligibility.get(i), "Eligible units must come before ineligible ones");
            }
        }
        for (int i = 1; i < firstIneligibleOrEnd(eligibility); i++) {
            assertTrue(scores.get(i - 1) >= scores.get(i), "Eligible list must be sorted by score");
        }
    }

    private int firstIneligibleOrEnd(List<Boolean> list) {
        int i = list.indexOf(false);
        return i < 0 ? list.size() : i;
    }

    @Test
    @DisplayName("Dispatch: auto-assignment picks the top ranked unit")
    void autoAssignPicksTopRecommendation() throws Exception {
        String id = createFire(23.8067, 90.3686);
        JsonNode body = recommendations(id, ADMIN);
        String topTeamId = null;
        for (JsonNode r : body.get("recommendations")) {
            if (r.get("eligible").asBoolean()) {
                topTeamId = r.get("teamId").asText();
                break;
            }
        }
        assertTrue(topTeamId != null, "A fire unit should be available for the test");

        MvcResult assigned = mockMvc.perform(post("/api/incidents/" + id + "/assign-team")
                        .header("Authorization", ADMIN))
                .andExpect(status().isOk())
                .andReturn();
        String chosen = objectMapper.readTree(assigned.getResponse().getContentAsString())
                .get("team").get("id").asText();
        assertEquals(topTeamId, chosen, "Auto-assignment must choose the highest ranked unit");

        // While deployed, that unit is no longer eligible.
        JsonNode after = recommendations(id, ADMIN);
        for (JsonNode r : after.get("recommendations")) {
            if (r.get("teamId").asText().equals(chosen)) {
                assertFalse(r.get("eligible").asBoolean());
            }
        }

        mockMvc.perform(post("/api/incidents/" + id + "/resolve")
                        .header("Authorization", TEAM))
                .andExpect(status().isOk());
    }
}
