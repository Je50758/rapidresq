package com.disaster;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 1 API standards: paging, filtering, sorting and safe summary DTOs.
 * Public read-only endpoint, so the test does not need a session.
 */
@SpringBootTest
@AutoConfigureMockMvc
class Phase8PagingTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("Search: first page has page metadata and AI scores")
    void firstPageHasMetadata() throws Exception {
        mockMvc.perform(get("/api/incidents/search").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.page", is(0)))
                .andExpect(jsonPath("$.size", is(2)))
                .andExpect(jsonPath("$.totalItems", greaterThanOrEqualTo(4)))
                .andExpect(jsonPath("$.totalPages", greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.hasNext", is(true)))
                .andExpect(jsonPath("$.hasPrevious", is(false)))
                .andExpect(jsonPath("$.items[0].id", notNullValue()))
                .andExpect(jsonPath("$.items[0].aiScore", notNullValue()))
                .andExpect(jsonPath("$.items[0].aiVerdict", notNullValue()));
    }

    @Test
    @DisplayName("Search: filters by disaster type")
    void filtersByType() throws Exception {
        mockMvc.perform(get("/api/incidents/search").param("type", "FLOOD"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].disasterType", is("FLOOD")))
                .andExpect(jsonPath("$.totalItems", greaterThanOrEqualTo(1)));
    }

    @Test
    @DisplayName("Search: filters by severity and status together")
    void filtersBySeverityAndStatus() throws Exception {
        mockMvc.perform(get("/api/incidents/search")
                        .param("severity", "CRITICAL")
                        .param("status", "VERIFIED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].severity", everyItem(is("CRITICAL"))))
                .andExpect(jsonPath("$.items[*].status", everyItem(is("VERIFIED"))));
    }

    @Test
    @DisplayName("Search: text query matches location")
    void textQueryMatchesLocation() throws Exception {
        mockMvc.perform(get("/api/incidents/search").param("q", "Korail"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems", is(1)))
                .andExpect(jsonPath("$.items[0].id", is("INC-101")));
    }

    @Test
    @DisplayName("Search: sorts by id ascending")
    void sortsById() throws Exception {
        mockMvc.perform(get("/api/incidents/search").param("sort", "id,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id", is("INC-101")))
                .andExpect(jsonPath("$.sort", is("id,asc")));
    }

    @Test
    @DisplayName("Search: page beyond the end returns an empty slice with the real total")
    void pageBeyondEnd() throws Exception {
        mockMvc.perform(get("/api/incidents/search")
                        .param("page", "99")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.totalItems", greaterThanOrEqualTo(4)))
                .andExpect(jsonPath("$.hasNext", is(false)));
    }

    @Test
    @DisplayName("Search: rejects bad filters and page sizes")
    void rejectsBadInput() throws Exception {
        mockMvc.perform(get("/api/incidents/search").param("type", "TORNADO"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/incidents/search").param("severity", "EXTREME"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/incidents/search").param("status", "LOST"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/incidents/search").param("size", "0"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/incidents/search").param("size", "101"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/incidents/search").param("sort", "price,desc"))
                .andExpect(status().isBadRequest());
    }
}
