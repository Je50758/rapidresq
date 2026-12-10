package com.disaster.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Live alert hub. Every signed-in browser keeps an EventSource open; the server
 * pushes new alerts down that channel the moment something happens (new report,
 * dispatch, resolution, false alarm, volunteer broadcast). The last 50 alerts are
 * kept so a freshly opened page can show recent history.
 */
@Service
public class AlertService {

    private static final Logger log = LoggerFactory.getLogger(AlertService.class);
    private static final int MAX_RECENT = 50;

    private final ObjectMapper objectMapper;
    private final NotificationService notificationService;
    private final AtomicLong counter = new AtomicLong(1);
    private final Map<String, CopyOnWriteArrayList<SseEmitter>> emitters = new ConcurrentHashMap<>();
    private final Deque<Map<String, Object>> recent = new ArrayDeque<>();

    @Autowired
    public AlertService(ObjectMapper objectMapper, NotificationService notificationService) {
        this.objectMapper = objectMapper;
        this.notificationService = notificationService;
    }

    public Map<String, Object> publish(String type, String title, String message,
                                       String severity, String incidentId) {
        Map<String, Object> alert = new LinkedHashMap<>();
        alert.put("id", "ALR-" + counter.getAndIncrement());
        alert.put("type", type);
        alert.put("title", title);
        alert.put("message", message);
        alert.put("severity", NotificationService.normalizeSeverity(severity));
        alert.put("category", NotificationService.categoryFor(type));
        alert.put("incidentId", incidentId);
        alert.put("createdAt", LocalDateTime.now().toString());

        synchronized (recent) {
            recent.addFirst(alert);
            while (recent.size() > MAX_RECENT) recent.removeLast();
        }

        // Store the alert per user and learn who wants it. If storage fails, still
        // push to every open browser so no live alert is silently lost.
        Set<String> recipients = null;
        try {
            recipients = notificationService.deliver(alert);
        } catch (Exception e) {
            log.error("Could not store notification history; broadcasting the alert to all clients", e);
        }

        broadcast(alert, recipients);
        return alert;
    }

    public List<Map<String, Object>> getRecent() {
        synchronized (recent) {
            return new ArrayList<>(recent);
        }
    }

    public SseEmitter subscribe(String username) {
        SseEmitter emitter = new SseEmitter(0L); // no server timeout; EventSource reconnects on its own
        CopyOnWriteArrayList<SseEmitter> list =
                emitters.computeIfAbsent(username == null ? "guest" : username, k -> new CopyOnWriteArrayList<>());
        list.add(emitter);

        Runnable clean = () -> {
            list.remove(emitter);
            if (list.isEmpty()) emitters.remove(username == null ? "guest" : username, list);
        };
        emitter.onCompletion(clean);
        emitter.onTimeout(clean);
        emitter.onError(e -> clean.run());

        try {
            emitter.send(SseEmitter.event().name("ready").data("{\"connected\":true}"));
        } catch (Exception ignored) {
            clean.run();
        }
        return emitter;
    }

    public int connectedClients() {
        return emitters.values().stream().mapToInt(List::size).sum();
    }

    private void broadcast(Map<String, Object> alert, Set<String> recipients) {
        String json;
        try {
            json = objectMapper.writeValueAsString(alert);
        } catch (Exception e) {
            return;
        }
        emitters.forEach((user, list) -> {
            if (recipients != null && !recipients.contains(user)) return;
            for (SseEmitter emitter : list) {
                try {
                    emitter.send(SseEmitter.event().name("alert").data(json));
                } catch (Exception ex) {
                    list.remove(emitter);
                }
            }
        });
    }
}
