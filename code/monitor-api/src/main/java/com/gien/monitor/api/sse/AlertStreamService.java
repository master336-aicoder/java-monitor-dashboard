package com.gien.monitor.api.sse;

import com.gien.monitor.alert.engine.AlertChangedEvent;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

@Slf4j
@Service
public class AlertStreamService {

    private static final long TIMEOUT_MS = 30 * 60 * 1000L;

    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();

    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        emitters.add(emitter);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> {
            emitters.remove(emitter);
            emitter.complete();
        });
        emitter.onError(ex -> emitters.remove(emitter));
        try {
            emitter.send(SseEmitter.event().name("connected").data(Map.of("status", "connected")));
        } catch (IOException ex) {
            emitters.remove(emitter);
        }
        return emitter;
    }

    @EventListener
    public void onAlertChanged(AlertChangedEvent event) {
        broadcast(event.type(), event.payload());
    }

    public void broadcast(String name, Object payload) {
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name(name == null ? "alert" : name).data(payload));
            } catch (Exception ex) {
                emitters.remove(emitter);
            }
        }
    }

    @Scheduled(fixedDelay = 30000L)
    public void heartbeat() {
        broadcast("ping", Map.of("timestamp", System.currentTimeMillis()));
    }

    @PreDestroy
    public void shutdown() {
        emitters.forEach(SseEmitter::complete);
        emitters.clear();
    }
}