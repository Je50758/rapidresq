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

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 11: role-aware dashboard payload.
 */
@SpringBootTest
@AutoConfigureMockMvc
class Phase17DashboardTest {

    private static final String ADMIN = "token-admin-123";
    private static final String TEAM = "token-team-123";
    private static final String CITIZEN = "token-citizen-123";
    private static final String VOLUNTEER = "token-volunteer-123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private JsonNode me(String token) throws Exception {
        MvcResult res = mockMvc.perform(get("/api/dashboard/me").header("Authorization", token))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString());
    }

    private String reportFire(String location) throws Exception {
        IncidentReportDto dto = new IncidentReportDto();
        dto.setDisasterType(DisasterType.FIRE);
        dto.setLocation(location);
        dto.setInjuredCount(1);
        dto.setSeverity(Severity.HIGH);
        dto.setFireAlarmLevel(2);
        mockMvc.perform(post("/api/incidents")
                        .header("Authorization", CITIZEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated());
        return location;
    }

    @Test
    @DisplayName("Dashboard: a session is required and every role gets its own view")
    void eachRoleGetsItsOwnPayload() throws Exception {
        mockMvc.perform(get("/api/dashboard/me")).andExpect(status().isUnauthorized());

        assertEquals("CITIZEN", me(CITIZEN).get("role").asText());
        assertEquals("VOLUNTEER", me(VOLUNTEER).get("role").asText());
        assertEquals("RESPONSE_TEAM", me(TEAM).get("role").asText());
        assertEquals("ADMIN", me(ADMIN).get("role").asText());

        for (String token : new String[]{CITIZEN, VOLUNTEER, TEAM, ADMIN}) {
            JsonNode body = me(token);
            assertTrue(body.get("quickActions").size() > 0);
            assertTrue(body.get("counts").has("activeIncidents"));
            assertTrue(body.has("myReports"));
            assertTrue(body.has("helpQueue"));
            assertTrue(body.get("trustScore").asInt() >= 0);
        }
    }

    @Test
    @DisplayName("Dashboard: my reports are private to the account that filed them")
    void myReportsArePrivate() throws Exception {
        String location = "Dashboard Private Test " + System.nanoTime();
        reportFire(location);

        JsonNode citizen = me(CITIZEN);
        boolean found = false;
        for (JsonNode row : citizen.get("myReports")) {
            if (location.equals(row.get("location").asText())) found = true;
        }
        assertTrue(found, "Citizen must see the report it just filed");

        JsonNode volunteer = me(VOLUNTEER);
        for (JsonNode row : volunteer.get("myReports")) {
            assertFalse(location.equals(row.get("location").asText()),
                    "Another account must not see this report in my reports");
        }
    }

    @Test
    @DisplayName("Dashboard: the help queue lists open reports without personal data")
    void helpQueueIsSafe() throws Exception {
        String location = "Dashboard Queue Test " + System.nanoTime();
        reportFire(location);

        JsonNode volunteer = me(VOLUNTEER);
        JsonNode queue = volunteer.get("helpQueue");
        assertTrue(queue.size() >= 1);
        boolean found = false;
        for (JsonNode row : queue) {
            assertFalse(row.has("reporterUsername"), "Queue must not expose reporters");
            assertFalse(row.has("phone"), "Queue must not expose phone numbers");
            assertEquals("REPORTED", row.get("status").asText());
            if (location.equals(row.get("location").asText())) found = true;
        }
        assertTrue(found, "The open report must appear in the help queue");

        JsonNode team = me(TEAM);
        assertTrue(team.get("assignedIncidents").isArray());
    }

    @Test
    @DisplayName("Dashboard: staff counts show live queue, stock and teams")
    void staffCountsAreLive() throws Exception {
        JsonNode counts = me(ADMIN).get("counts");
        assertTrue(counts.get("activeIncidents").asInt() >= 1);
        assertTrue(counts.get("pendingVerifications").asInt() >= 1);
        assertTrue(counts.get("lowStock").asInt() >= 2);
        assertTrue(counts.get("teamsAvailable").asInt() >= 1);

        JsonNode citizen = me(CITIZEN);
        assertEquals(0, citizen.get("assignedIncidents").size(),
                "Citizens do not get the dispatch list");
    }
}
