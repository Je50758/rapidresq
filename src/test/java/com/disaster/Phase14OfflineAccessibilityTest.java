package com.disaster;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 8: the offline shell, the saved-report queue and the accessibility hooks
 * are static files, so these tests check that the browser receives them intact.
 */
@SpringBootTest
@AutoConfigureMockMvc
class Phase14OfflineAccessibilityTest {

    @Autowired
    private MockMvc mockMvc;

    private String body(String path) throws Exception {
        MvcResult res = mockMvc.perform(get(path))
                .andExpect(status().isOk())
                .andReturn();
        return res.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("Offline: the service worker is served and keeps live API calls out of the cache")
    void serviceWorkerIsServed() throws Exception {
        String js = body("/sw.js");
        assertTrue(js.contains("rrq-shell-"), "The worker should name its cache");
        assertTrue(js.contains("/offline.html"), "The worker should fall back to the offline page");
        assertTrue(js.contains("startsWith('/api/')"), "API calls must skip the cache");
        assertTrue(js.contains("addAll"), "The app shell should be pre-cached");
    }

    @Test
    @DisplayName("Offline: the fallback page explains the state and gives the emergency number")
    void offlinePageIsServed() throws Exception {
        String html = body("/offline.html");
        assertTrue(html.contains("You are offline"));
        assertTrue(html.contains("999"), "The offline page must show the national emergency number");
        assertTrue(html.contains("id=\"main-content\""), "The offline page needs a main landmark");
    }

    @Test
    @DisplayName("Offline: the client stores failed reports in IndexedDB and flushes them later")
    void clientHasReportOutbox() throws Exception {
        String js = body("/js/api.js");
        assertTrue(js.contains("indexedDB"), "The client should use IndexedDB for the outbox");
        assertTrue(js.contains("rrq_offline"), "The outbox database should have a fixed name");
        assertTrue(js.contains("queueIncidentReport"), "A report must be storable while offline");
        assertTrue(js.contains("flushOutbox"), "Stored reports must be sent when the connection returns");
        assertTrue(js.contains("navigator.onLine"), "The client should watch the connection state");
        assertTrue(js.contains("serviceWorker"), "The client should register the worker");
    }

    @Test
    @DisplayName("Accessibility: skip link, contrast mode, language layer and live regions exist")
    void accessibilityHooksExist() throws Exception {
        String js = body("/js/api.js");
        assertTrue(js.contains("rrq-skip-link"), "Every page needs a skip link");
        assertTrue(js.contains("data-contrast"), "Contrast mode must be switchable");
        assertTrue(js.contains("prefers-reduced-motion") || body("/css/styles.css").contains("prefers-reduced-motion"),
                "The styles must respect reduced motion");
        assertTrue(js.contains("aria-live"), "Toasts and alert lists should be live regions");
        assertTrue(js.contains("Escape"), "The alert panel should close with the Escape key");

        String css = body("/css/styles.css");
        assertTrue(css.contains(".skip-link"), "Skip link styles are missing");
        assertTrue(css.contains("[data-contrast=\"high\"]"), "High-contrast styles are missing");
        assertTrue(css.contains(":focus-visible"), "Keyboard focus needs a visible outline");
    }

    @Test
    @DisplayName("Language: Bangla and English dictionaries cover navigation and the landing page")
    void languageLayerIsWired() throws Exception {
        String js = body("/js/api.js");
        assertTrue(js.contains("bn:"), "A Bangla dictionary is missing");
        assertTrue(js.contains("nav.shelters"), "Navigation keys are missing");
        assertTrue(js.contains("মূল বিষয়বস্তুতে যান"), "The skip link needs a Bangla label");

        String index = body("/index.html");
        assertTrue(index.contains("data-i18n=\"hero.title\""), "The hero title must be translatable");
        assertTrue(index.contains("data-i18n=\"kpi.active\""), "KPI labels must be translatable");
        assertFalse(index.contains("data-i18n=\"missing.key\""));

        String report = body("/report-incident.html");
        assertTrue(report.contains("queueIncidentReport"), "The report form must save to the outbox when offline");
    }
}
