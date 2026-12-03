package com.gien.monitor.alert.notify;

import com.gien.monitor.common.util.JsonUtils;
import com.gien.monitor.dao.entity.AlertEvent;
import com.gien.monitor.dao.entity.NotifyChannel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Generic webhook sender. Covers DingTalk / WeCom / LanXin / custom hooks: the channel config holds
 * the target url plus an optional payload template marker.
 */
@Slf4j
@Component
public class WebhookSender implements ChannelSender {

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    @Override
    public String type() {
        return "WEBHOOK";
    }

    @Override
    public void send(NotifyChannel channel, AlertEvent event, String subject, String content) throws Exception {
        Map<String, Object> config = parse(channel.getConfig());
        Object url = config.get("url");
        if (url == null) {
            throw new IllegalStateException("webhook url is not configured");
        }
        String text = subject + "\n" + content;
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("msgtype", "text");
        payload.put("text", Map.of("content", text));
        payload.put("eventId", event.getId());
        payload.put("level", event.getLevel());
        payload.put("status", event.getStatus());
        String body = JsonUtils.toJson(payload);
        HttpRequest request = HttpRequest.newBuilder(URI.create(url.toString()))
                .timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 300) {
            throw new IllegalStateException("webhook returned " + response.statusCode());
        }
    }

    private Map<String, Object> parse(String config) {
        if (config == null || config.isBlank()) {
            return Map.of();
        }
        try {
            return JsonUtils.toMap(config);
        } catch (Exception ex) {
            log.warn("invalid webhook channel config: {}", ex.getMessage());
            return Map.of();
        }
    }
}