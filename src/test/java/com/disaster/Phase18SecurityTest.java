package com.disaster;

import com.disaster.dto.SosRequestDto;
import com.disaster.models.SosCategory;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Phase 12: security headers and rate limits.
 *
 * <p>This context turns the limiter on with small budgets. All other test classes run
 * with the limiter off (see src/test/resources/application.properties).</p>
 */
@SpringBootTest(properties = {
        "rrq.rate-limit.enabled=true",
        "rrq.rate-limit.login-per-minute=2",
        "rrq.rate-limit.register-per-minute=2",
        "rrq.rate-limit.write-per-minute=3"
})
@AutoConfigureMockMvc
class Phase18SecurityTest {

    private static final String CITIZEN = "token-citizen-123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("Security headers: pages and API responses carry the browser guards")
    void securityHeadersArePresent() throws Exception {
        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(header().string("Cross-Origin-Opener-Policy", "same-origin"))
                .andExpect(header().string("Permissions-Policy",
                        "geolocation=(self), camera=(), microphone=()"))
                .andExpect(header().string("Content-Security-Policy",
                        org.hamcrest.Matchers.allOf(
                                org.hamcrest.Matchers.containsString("default-src 'self'"),
                                org.hamcrest.Matchers.containsString("frame-ancestors 'none'"),
                                org.hamcrest.Matchers.containsString("object-src 'none'"),
                                org.hamcrest.Matchers.containsString("https://unpkg.com"))));

        mockMvc.perform(get("/api/public/stats"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("Pragma", "no-cache"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));

        // An error response must still carry the headers.
        mockMvc.perform(get("/does-not-exist-page"))
                .andExpect(header().string("X-Frame-Options", "DENY"));
    }

    @Test
    @DisplayName("Rate limit: repeated sign-in attempts return 429 with Retry-After")
    void loginIsRateLimited() throws Exception {
        String body = "{\"username\":\"nobody\",\"password\":\"wrong-password\"}";

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.error").value("Too Many Requests"));
    }

    @Test
    @DisplayName("Rate limit: writes over the budget return 429, reads stay open")
    void writesAreRateLimitedButReadsAreNot() throws Exception {
        SosRequestDto sos = new SosRequestDto();
        sos.setCategory(SosCategory.MEDICAL);
        sos.setLocation("Rate Limit Test " + System.nanoTime());
        sos.setAffectedPeople(1);
        String json = objectMapper.writeValueAsString(sos);

        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/sos")
                            .header("Authorization", CITIZEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json))
                    .andExpect(status().isCreated());
        }

        mockMvc.perform(post("/api/sos")
                        .header("Authorization", CITIZEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"));

        for (int i = 0; i < 10; i++) {
            mockMvc.perform(get("/api/public/stats")).andExpect(status().isOk());
            mockMvc.perform(get("/api/incidents").header("Authorization", CITIZEN)).andExpect(status().isOk());
        }
    }
}
