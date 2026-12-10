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

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 4: missing-person registry, privacy, sightings and reunification claims.
 */
@SpringBootTest
@AutoConfigureMockMvc
class Phase10MissingPersonTest {

    private static final String CITIZEN = "token-citizen-123";
    private static final String ADMIN = "token-admin-123";
    private static final String VOLUNTEER = "token-volunteer-123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String createPerson(String name) throws Exception {
        String body = "{\"fullName\":\"" + name + "\",\"age\":9,\"gender\":\"FEMALE\","
                + "\"description\":\"Wearing a yellow frock.\","
                + "\"lastSeenLocation\":\"Mirpur 10 bus stand, Dhaka\",\"lastSeenAt\":\"2026-12-09\"}";
        MvcResult result = mockMvc.perform(post("/api/missing-persons")
                        .header("Authorization", CITIZEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("id").asText();
    }

    private String addClaim(String personId, String token) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/missing-persons/" + personId + "/claims")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"relationship\":\"Aunt\",\"message\":\"She is with me.\",\"contactPhone\":\"01700000000\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText();
    }

    @Test
    @DisplayName("Registry: public list hides the reporter and works without login")
    void publicRegistryHidesReporter() throws Exception {
        String id = createPerson("Ayesha Test");
        mockMvc.perform(get("/api/missing-persons").param("q", "Ayesha Test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id", hasItem(id)))
                .andExpect(jsonPath("$.items[0].reportedBy").doesNotExist())
                .andExpect(jsonPath("$.items[0].fullName", is("Ayesha Test")))
                .andExpect(jsonPath("$.totalItems", is(1)));
        mockMvc.perform(get("/api/missing-persons/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reportedBy").doesNotExist());
    }

    @Test
    @DisplayName("Registry: reporting needs a login and valid input")
    void reportValidation() throws Exception {
        mockMvc.perform(post("/api/missing-persons")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"No Login\",\"gender\":\"MALE\",\"lastSeenLocation\":\"Dhaka\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/missing-persons")
                        .header("Authorization", CITIZEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"gender\":\"MALE\",\"lastSeenLocation\":\"Dhaka\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/missing-persons")
                        .header("Authorization", CITIZEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Too Old\",\"age\":200,\"gender\":\"MALE\",\"lastSeenLocation\":\"Dhaka\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/missing-persons")
                        .header("Authorization", CITIZEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Bad Gender\",\"gender\":\"ROBOT\",\"lastSeenLocation\":\"Dhaka\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Registry: created case starts MISSING and is open")
    void createdCaseState() throws Exception {
        String id = createPerson("Rahim Test");
        mockMvc.perform(get("/api/missing-persons/" + id))
                .andExpect(jsonPath("$.id", startsWith("MP-")))
                .andExpect(jsonPath("$.status", is("MISSING")))
                .andExpect(jsonPath("$.open", is(true)))
                .andExpect(jsonPath("$.lastSeenAt", is("2026-12-09")));
    }

    @Test
    @DisplayName("Sightings: only verified sightings are public")
    void sightingVerification() throws Exception {
        String personId = createPerson("Sighting Test");
        MvcResult created = mockMvc.perform(post("/api/missing-persons/" + personId + "/sightings")
                        .header("Authorization", VOLUNTEER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"location\":\"Kazipara bazar\",\"description\":\"Seen near the tea stall.\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.state", is("PENDING")))
                .andReturn();
        String sightingId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(get("/api/missing-persons/" + personId + "/sightings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", is(0)));

        mockMvc.perform(patch("/api/missing-persons/admin/" + personId + "/sightings/" + sightingId)
                        .header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"state\":\"VERIFIED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state", is("VERIFIED")));

        mockMvc.perform(get("/api/missing-persons/" + personId + "/sightings"))
                .andExpect(jsonPath("$.length()", is(1)))
                .andExpect(jsonPath("$[0].location", is("Kazipara bazar")))
                .andExpect(jsonPath("$[0].reportedBy").doesNotExist());

        // A sighting moves the case to SIGHTED
        mockMvc.perform(get("/api/missing-persons/" + personId).header("Authorization", ADMIN))
                .andExpect(jsonPath("$.status", is("SIGHTED")));
    }

    @Test
    @DisplayName("Claims: only reporter or staff can list; duplicate pending is blocked")
    void claimAccessAndDuplicates() throws Exception {
        String personId = createPerson("Claim Test");
        addClaim(personId, VOLUNTEER);

        mockMvc.perform(post("/api/missing-persons/" + personId + "/claims")
                        .header("Authorization", VOLUNTEER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"relationship\":\"Aunt\",\"contactPhone\":\"01700000001\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/missing-persons/" + personId + "/claims")
                        .header("Authorization", ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", is(1)))
                .andExpect(jsonPath("$[0].contactPhone", is("01700000000")));

        mockMvc.perform(get("/api/missing-persons/" + personId + "/claims")
                        .header("Authorization", CITIZEN))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/missing-persons/" + personId + "/claims"))
                .andExpect(status().isUnauthorized());
        // Response teams are staff and may coordinate a reunion.
        mockMvc.perform(get("/api/missing-persons/" + personId + "/claims")
                        .header("Authorization", "token-team-123"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Claims: approval marks the person FOUND SAFE")
    void approvalReunites() throws Exception {
        String personId = createPerson("Reunion Test");
        String claimId = addClaim(personId, VOLUNTEER);

        mockMvc.perform(patch("/api/missing-persons/admin/" + personId + "/claims/" + claimId)
                        .header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"state\":\"APPROVED\",\"note\":\"Identity checked by phone.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state", is("APPROVED")));

        mockMvc.perform(get("/api/missing-persons/" + personId))
                .andExpect(jsonPath("$.status", is("FOUND_SAFE")))
                .andExpect(jsonPath("$.open", is(false)))
                .andExpect(jsonPath("$.resolvedAt").isNotEmpty());
    }

    @Test
    @DisplayName("Status: only reporter or staff can move a case")
    void statusRules() throws Exception {
        String personId = createPerson("Status Test");
        mockMvc.perform(patch("/api/missing-persons/" + personId + "/status")
                        .header("Authorization", VOLUNTEER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"FOUND_SAFE\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/missing-persons/" + personId + "/status")
                        .header("Authorization", CITIZEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"BANANA\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/missing-persons/" + personId + "/status")
                        .header("Authorization", CITIZEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"FOUND_SAFE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("FOUND_SAFE")));
    }

    @Test
    @DisplayName("Status: deceased needs staff and a note; public list hides it")
    void deceasedPrivacy() throws Exception {
        String personId = createPerson("Deceased Test");
        mockMvc.perform(patch("/api/missing-persons/" + personId + "/status")
                        .header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DECEASED\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch("/api/missing-persons/" + personId + "/status")
                        .header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DECEASED\",\"note\":\"Confirmed by hospital.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("DECEASED")));

        mockMvc.perform(get("/api/missing-persons").param("q", "Deceased Test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems", is(0)));
        mockMvc.perform(get("/api/missing-persons/admin/" + personId).header("Authorization", ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reportedBy", is("citizen1")));
        mockMvc.perform(get("/api/missing-persons/admin/" + personId))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/missing-persons/admin/all").header("Authorization", ADMIN).param("status", "DECEASED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id", hasItem(personId)))
                .andExpect(jsonPath("$.items[0].reportedBy", is("citizen1")));
    }

    @Test
    @DisplayName("Registry: paging and search work; staff endpoints are protected")
    void pagingAndAccess() throws Exception {
        mockMvc.perform(get("/api/missing-persons").param("size", "1").param("q", "Test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size", is(1)))
                .andExpect(jsonPath("$.items.length()", is(1)));
        mockMvc.perform(get("/api/missing-persons").param("size", "999"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/missing-persons/admin/all"))
                .andExpect(status().isUnauthorized());
    }
}
