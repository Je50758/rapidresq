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

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 3: SOS requests, access rules and the enforced lifecycle.
 */
@SpringBootTest
@AutoConfigureMockMvc
class Phase9SosTest {

    private static final String CITIZEN = "token-citizen-123";
    private static final String ADMIN = "token-admin-123";
    private static final String TEAM = "token-team-123";
    private static final String VOLUNTEER = "token-volunteer-123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String createSos(String token, String category) throws Exception {
        String body = "{\"category\":\"" + category + "\",\"location\":\"Mirpur 10, Dhaka\","
                + "\"description\":\"Family trapped on the first floor.\",\"affectedPeople\":4,"
                + "\"latitude\":23.8067,\"longitude\":90.3686}";
        MvcResult result = mockMvc.perform(post("/api/sos")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("id").asText();
    }

    private void move(String id, String status, String extraJson) throws Exception {
        String body = "{\"status\":\"" + status + "\"" + (extraJson == null ? "" : "," + extraJson) + "}";
        mockMvc.perform(patch("/api/sos/" + id + "/status")
                        .header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is(status)));
    }

    @Test
    @DisplayName("SOS: signed-in citizen can create a request")
    void citizenCreatesRequest() throws Exception {
        mockMvc.perform(post("/api/sos")
                        .header("Authorization", CITIZEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"category\":\"MEDICAL\",\"location\":\"Dhanmondi 27\","
                                + "\"description\":\"Elderly person needs oxygen.\",\"affectedPeople\":1}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", startsWith("SOS-")))
                .andExpect(jsonPath("$.status", is("SUBMITTED")))
                .andExpect(jsonPath("$.username", is("citizen1")))
                .andExpect(jsonPath("$.category", is("MEDICAL")))
                .andExpect(jsonPath("$.open", is(true)));
    }

    @Test
    @DisplayName("SOS: anonymous users cannot create or read requests")
    void anonymousRejected() throws Exception {
        mockMvc.perform(post("/api/sos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"category\":\"RESCUE\",\"location\":\"Savar\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/sos/my-requests"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/sos/active"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("SOS: validation rejects missing fields and unknown categories")
    void validationRejectsBadInput() throws Exception {
        mockMvc.perform(post("/api/sos")
                        .header("Authorization", CITIZEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"location\":\"No category here\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/sos")
                        .header("Authorization", CITIZEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"category\":\"MEDICAL\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/sos")
                        .header("Authorization", CITIZEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"category\":\"ALIEN_ATTACK\",\"location\":\"Dhaka\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("SOS: owner sees the request; another citizen cannot")
    void ownerOnlyRead() throws Exception {
        String id = createSos(CITIZEN, "SHELTER");
        mockMvc.perform(get("/api/sos/" + id).header("Authorization", CITIZEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(id)));
        mockMvc.perform(get("/api/sos/" + id).header("Authorization", VOLUNTEER))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/sos/my-requests").header("Authorization", CITIZEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(id)));
        mockMvc.perform(get("/api/sos/" + id).header("Authorization", ADMIN))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("SOS: staff queue is restricted to admin and response teams")
    void staffQueueAccess() throws Exception {
        mockMvc.perform(get("/api/sos/active").header("Authorization", ADMIN))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/sos/active").header("Authorization", TEAM))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/sos/active").header("Authorization", CITIZEN))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/sos/active").header("Authorization", VOLUNTEER))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("SOS: full lifecycle with enforced order")
    void fullLifecycle() throws Exception {
        String id = createSos(CITIZEN, "RESCUE");

        // Cannot skip straight to RESOLVED
        mockMvc.perform(patch("/api/sos/" + id + "/status")
                        .header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"RESOLVED\"}"))
                .andExpect(status().isBadRequest());

        move(id, "UNDER_REVIEW", "\"note\":\"Calling the reporter\"");
        move(id, "VERIFIED", null);

        // Assignment needs a real team
        mockMvc.perform(patch("/api/sos/" + id + "/status")
                        .header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ASSIGNED\"}"))
                .andExpect(status().isBadRequest());

        move(id, "ASSIGNED", "\"teamId\":\"TEAM-RSC01\"");
        mockMvc.perform(get("/api/sos/" + id).header("Authorization", ADMIN))
                .andExpect(jsonPath("$.assignedTeamId", is("TEAM-RSC01")))
                .andExpect(jsonPath("$.assignedTeamName", is("Coast Guard & Rapid Disaster Response")));

        move(id, "ACKNOWLEDGED", null);
        move(id, "IN_PROGRESS", null);
        move(id, "RESOLVED", "\"note\":\"Family evacuated safely\"");

        mockMvc.perform(get("/api/sos/" + id).header("Authorization", ADMIN))
                .andExpect(jsonPath("$.status", is("RESOLVED")))
                .andExpect(jsonPath("$.open", is(false)))
                .andExpect(jsonPath("$.resolvedAt").isNotEmpty());
    }

    @Test
    @DisplayName("SOS: rejection needs a written reason")
    void rejectionNeedsReason() throws Exception {
        String id = createSos(CITIZEN, "OTHER");
        mockMvc.perform(patch("/api/sos/" + id + "/status")
                        .header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"REJECTED\"}"))
                .andExpect(status().isBadRequest());
        move(id, "REJECTED", "\"note\":\"Duplicate of SOS-1001\"");
    }

    @Test
    @DisplayName("SOS: citizen can cancel before assignment, not after")
    void cancelRules() throws Exception {
        String id = createSos(CITIZEN, "FOOD_WATER");
        mockMvc.perform(post("/api/sos/" + id + "/cancel").header("Authorization", CITIZEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("CANCELLED")));
        mockMvc.perform(post("/api/sos/" + id + "/cancel").header("Authorization", CITIZEN))
                .andExpect(status().isBadRequest());

        String assigned = createSos(CITIZEN, "MEDICAL");
        move(assigned, "UNDER_REVIEW", null);
        move(assigned, "VERIFIED", null);
        move(assigned, "ASSIGNED", "\"teamId\":\"TEAM-MED01\"");
        mockMvc.perform(post("/api/sos/" + assigned + "/cancel").header("Authorization", CITIZEN))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("SOS: volunteers cannot change status")
    void volunteerCannotChangeStatus() throws Exception {
        String id = createSos(CITIZEN, "EVACUATION");
        mockMvc.perform(patch("/api/sos/" + id + "/status")
                        .header("Authorization", VOLUNTEER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"UNDER_REVIEW\"}"))
                .andExpect(status().isForbidden());
    }
}
