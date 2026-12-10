package com.disaster;

import com.disaster.dto.SosRequestDto;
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

import java.util.Map;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 6: per-user notification history and notification preferences.
 */
@SpringBootTest
@AutoConfigureMockMvc
class Phase12NotificationTest {

    private static final String ADMIN = "token-admin-123";
    private static final String CITIZEN = "token-citizen-123";
    private static final String VOLUNTEER = "token-volunteer-123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private JsonNode history(String token, String query) throws Exception {
        MvcResult res = mockMvc.perform(get("/api/notifications" + query)
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString());
    }

    private JsonNode findByTitle(JsonNode list, String title) {
        for (JsonNode n : list) {
            if (title.equals(n.path("title").asText())) return n;
        }
        return null;
    }

    private void setPrefs(String token, Map<String, Object> body) throws Exception {
        mockMvc.perform(put("/api/notifications/preferences")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Notifications: history needs a session and only shows the caller's rows")
    void historyIsPrivate() throws Exception {
        mockMvc.perform(get("/api/notifications"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/notifications/unread-count"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/notifications/preferences"))
                .andExpect(status().isUnauthorized());

        JsonNode own = history(CITIZEN, "");
        assertTrue(own.isArray(), "History must be a list");

        // Publish one alert so the admin is guaranteed to own a row, then try to
        // read that admin row as the citizen.
        mockMvc.perform(post("/api/alerts/test").header("Authorization", ADMIN))
                .andExpect(status().isOk());
        JsonNode adminRows = history(ADMIN, "?limit=1");
        assertTrue(adminRows.size() > 0, "The admin should have at least one stored notification");
        String foreignId = adminRows.get(0).get("id").asText();
        mockMvc.perform(post("/api/notifications/" + foreignId + "/read")
                        .header("Authorization", CITIZEN))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Notifications: a live alert is stored, counted, then marked read")
    void storedAlertCanBeMarkedRead() throws Exception {
        MvcResult sent = mockMvc.perform(post("/api/alerts/test")
                        .header("Authorization", ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.category", is("SYSTEM")))
                .andReturn();
        String alertId = objectMapper.readTree(sent.getResponse().getContentAsString()).get("id").asText();

        JsonNode rows = history(CITIZEN, "?limit=200");
        JsonNode row = findByTitle(rows, "Test alert delivered");
        assertNotNull(row, "The citizen should receive the stored test alert");
        assertFalse(row.get("read").asBoolean(), "A new notification starts unread");
        String notificationId = row.get("id").asText();

        mockMvc.perform(get("/api/notifications/unread-count").header("Authorization", CITIZEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unread", greaterThanOrEqualTo(1)));

        mockMvc.perform(post("/api/notifications/" + notificationId + "/read")
                        .header("Authorization", CITIZEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(notificationId)))
                .andExpect(jsonPath("$.read", is(true)));

        JsonNode unread = history(CITIZEN, "?unread=true&limit=200");
        for (JsonNode n : unread) {
            assertFalse(notificationId.equals(n.get("id").asText()), "Read row must leave the unread list");
        }

        mockMvc.perform(post("/api/notifications/read-all")
                        .header("Authorization", CITIZEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.marked", notNullValue()));
        JsonNode afterAll = history(CITIZEN, "?unread=true&limit=200");
        assertEquals(0, afterAll.size(), "Mark-all must clear every unread row");

        // Live alerts keep the same id shape, so the panel can match stream frames.
        assertTrue(alertId.startsWith("ALR-"));
    }

    @Test
    @DisplayName("Preferences: partial updates persist, category switches work, and values are validated")
    void preferencesPersistAndValidate() throws Exception {
        try {
            setPrefs(CITIZEN, Map.of("minSeverity", "WARNING", "desktopEnabled", false));
            mockMvc.perform(get("/api/notifications/preferences").header("Authorization", CITIZEN))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.minSeverity", is("WARNING")))
                    .andExpect(jsonPath("$.desktopEnabled", is(false)))
                    .andExpect(jsonPath("$.incidentAlerts", is(true)))
                    .andExpect(jsonPath("$.sosAlerts", is(true)));

            // A partial update keeps the earlier values.
            setPrefs(CITIZEN, Map.of("sosAlerts", false));
            mockMvc.perform(get("/api/notifications/preferences").header("Authorization", CITIZEN))
                    .andExpect(jsonPath("$.sosAlerts", is(false)))
                    .andExpect(jsonPath("$.minSeverity", is("WARNING")));

            mockMvc.perform(put("/api/notifications/preferences")
                            .header("Authorization", CITIZEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("minSeverity", "LOUD"))))
                    .andExpect(status().isBadRequest());
        } finally {
            setPrefs(CITIZEN, Map.of("minSeverity", "INFO", "desktopEnabled", true, "sosAlerts", true));
        }
    }

    @Test
    @DisplayName("Preferences: turning SOS alerts off stops the history row for that user only")
    void sosPreferenceFiltersHistory() throws Exception {
        String marker = "Pref Test " + System.nanoTime();
        try {
            setPrefs(CITIZEN, Map.of("sosAlerts", false));

            SosRequestDto dto = new SosRequestDto();
            dto.setCategory(SosCategory.RESCUE);
            dto.setLocation(marker);
            dto.setAffectedPeople(3);
            mockMvc.perform(post("/api/sos")
                            .header("Authorization", CITIZEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(dto)))
                    .andExpect(status().isCreated());

            boolean citizenHasIt = false;
            for (JsonNode n : history(CITIZEN, "?category=SOS&limit=200")) {
                if (n.path("message").asText().contains(marker)) citizenHasIt = true;
            }
            assertFalse(citizenHasIt, "SOS alerts are off for this user, so no row should be stored");

            boolean adminHasIt = false;
            for (JsonNode n : history(ADMIN, "?category=SOS&limit=200")) {
                if (n.path("message").asText().contains(marker)) adminHasIt = true;
            }
            assertTrue(adminHasIt, "Other users with default settings still receive the SOS alert");
        } finally {
            setPrefs(CITIZEN, Map.of("sosAlerts", true));
        }
    }

    @Test
    @DisplayName("Preferences: a severity floor hides lower alerts")
    void severityFloorFiltersHistory() throws Exception {
        try {
            int before = history(CITIZEN, "?limit=200").size();
            setPrefs(CITIZEN, Map.of("minSeverity", "CRITICAL"));
            mockMvc.perform(post("/api/alerts/test").header("Authorization", ADMIN))
                    .andExpect(status().isOk());

            int after = history(CITIZEN, "?limit=200").size();
            assertEquals(before, after, "An INFO alert must be below a CRITICAL floor, so no row is added");
        } finally {
            setPrefs(CITIZEN, Map.of("minSeverity", "INFO"));
        }
    }
}
