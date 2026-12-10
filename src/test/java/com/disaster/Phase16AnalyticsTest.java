package com.disaster;

import com.disaster.dto.IncidentReportDto;
import com.disaster.dto.SosRequestDto;
import com.disaster.models.DisasterType;
import com.disaster.models.Severity;
import com.disaster.models.SosCategory;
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

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 10: analytics series and daily timelines.
 */
@SpringBootTest
@AutoConfigureMockMvc
class Phase16AnalyticsTest {

    private static final String ADMIN = "token-admin-123";
    private static final String TEAM = "token-team-123";
    private static final String CITIZEN = "token-citizen-123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private JsonNode insights(int days, String token) throws Exception {
        MvcResult res = mockMvc.perform(get("/api/analytics/insights")
                        .param("days", String.valueOf(days))
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString());
    }

    @Test
    @DisplayName("Analytics: staff only, and the window is limited to 1–90 days")
    void accessAndWindowValidation() throws Exception {
        mockMvc.perform(get("/api/analytics/insights"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/analytics/insights").header("Authorization", CITIZEN))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/analytics/insights").param("days", "0").header("Authorization", ADMIN))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/analytics/insights").param("days", "91").header("Authorization", ADMIN))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/analytics/insights").param("days", "7").header("Authorization", TEAM))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days").value(7))
                .andExpect(jsonPath("$.incidentTimeline.length()").value(7))
                .andExpect(jsonPath("$.sosTimeline.length()").value(7));
    }

    @Test
    @DisplayName("Timeline: days are consecutive and end today")
    void timelineIsConsecutive() throws Exception {
        JsonNode body = insights(14, ADMIN);
        JsonNode timeline = body.get("incidentTimeline");
        assertEquals(14, timeline.size());
        LocalDate today = LocalDate.now();
        assertEquals(today.minusDays(13).toString(), timeline.get(0).get("date").asText());
        assertEquals(today.toString(), timeline.get(13).get("date").asText());

        for (int i = 0; i < timeline.size(); i++) {
            JsonNode point = timeline.get(i);
            assertEquals(today.minusDays(13 - i).toString(), point.get("date").asText());
            assertTrue(point.get("reported").asInt() >= 0);
            assertTrue(point.get("resolved").asInt() >= 0);
        }
    }

    @Test
    @DisplayName("Timeline: a new incident and a new SOS show up today")
    void newRecordsAppearOnTodaySeries() throws Exception {
        JsonNode before = insights(7, ADMIN);
        int beforeReports = before.get("incidentTimeline").get(6).get("reported").asInt();
        int beforeSos = before.get("sosTimeline").get(6).get("created").asInt();
        int beforeSosCategory = before.get("sos").get("byCategory").get("RESCUE").asInt();

        IncidentReportDto incident = new IncidentReportDto();
        incident.setDisasterType(DisasterType.FIRE);
        incident.setLocation("Analytics Test Point " + System.nanoTime());
        incident.setInjuredCount(1);
        incident.setSeverity(Severity.HIGH);
        incident.setFireAlarmLevel(2);
        mockMvc.perform(post("/api/incidents")
                        .header("Authorization", CITIZEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(incident)))
                .andExpect(status().isCreated());

        SosRequestDto sos = new SosRequestDto();
        sos.setCategory(SosCategory.RESCUE);
        sos.setLocation("Analytics SOS Test " + System.nanoTime());
        sos.setAffectedPeople(2);
        mockMvc.perform(post("/api/sos")
                        .header("Authorization", CITIZEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sos)))
                .andExpect(status().isCreated());

        JsonNode after = insights(7, ADMIN);
        assertEquals(beforeReports + 1, after.get("incidentTimeline").get(6).get("reported").asInt());
        assertEquals(beforeSos + 1, after.get("sosTimeline").get(6).get("created").asInt());
        assertEquals(beforeSosCategory + 1, after.get("sos").get("byCategory").get("RESCUE").asInt());
    }

    @Test
    @DisplayName("Analytics: breakdowns add up and the operational snapshot is present")
    void breakdownsAreConsistent() throws Exception {
        JsonNode body = insights(14, TEAM);
        JsonNode incidents = body.get("incidents");
        int total = incidents.get("total").asInt();
        assertEquals(total, incidents.get("active").asInt() + incidents.get("resolved").asInt());

        int typeSum = 0;
        for (JsonNode v : incidents.get("byType")) typeSum += v.asInt();
        assertEquals(total, typeSum, "Type counts must add up to the incident total");

        int severitySum = 0;
        for (JsonNode v : incidents.get("bySeverity")) severitySum += v.asInt();
        assertEquals(total, severitySum, "Severity counts must add up to the incident total");

        JsonNode sos = body.get("sos");
        int sosTotal = sos.get("total").asInt();
        int sosStatusSum = 0;
        for (JsonNode v : sos.get("byStatus")) sosStatusSum += v.asInt();
        assertEquals(sosTotal, sosStatusSum, "SOS status counts must add up");

        JsonNode missing = body.get("missingPersons");
        int missingSum = 0;
        for (JsonNode v : missing.get("byStatus")) missingSum += v.asInt();
        assertEquals(missing.get("total").asInt(), missingSum);

        assertTrue(body.get("teams").get("total").asInt() >= 1);
        assertTrue(body.get("inventory").get("stockLines").asInt() >= 8);
        assertTrue(body.get("inventory").get("totalUnits").asLong() > 0);
        assertTrue(incidents.get("averageResponseMinutes").asDouble() > 0);
        assertTrue(body.hasNonNull("generatedAt"));
    }
}
