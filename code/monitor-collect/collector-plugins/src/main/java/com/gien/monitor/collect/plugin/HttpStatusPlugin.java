package com.gien.monitor.collect.plugin;

import com.gien.monitor.collect.spi.CollectContext;
import com.gien.monitor.collect.spi.CollectResult;
import com.gien.monitor.collect.spi.CollectorPlugin;
import com.gien.monitor.common.metric.MetricPoint;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * HTTP endpoint collector. Understands the nginx stub_status payload and otherwise reports
 * availability and response time.
 */
@Slf4j
@Component
public class HttpStatusPlugin implements CollectorPlugin {

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    @Override
    public String code() {
        return "http-status";
    }

    @Override
    public String name() {
        return "HTTP Endpoint Collector";
    }

    @Override
    public String targetType() {
        return "HTTP";
    }

    @Override
    public boolean testConnection(CollectContext context) {
        try {
            return fetch(context).statusCode() < 500;
        } catch (Exception ex) {
            return false;
        }
    }

    @Override
    public CollectResult collect(CollectContext context) {
        long started = System.currentTimeMillis();
        try {
            HttpResponse<String> response = fetch(context);
            long cost = System.currentTimeMillis() - started;
            List<MetricPoint> points = parse(PluginSupport.objectId(context), response.body());
            PluginSupport.builder("COMPONENT", PluginSupport.objectId(context))
                    .add("http.status_code", response.statusCode())
                    .add("http.response_ms", cost)
                    .add("http.available", response.statusCode() < 500 ? 1 : 0)
                    .build().forEach(points::add);
            return CollectResult.ok(points, cost);
        } catch (Exception ex) {
            long cost = System.currentTimeMillis() - started;
            List<MetricPoint> points = new ArrayList<>();
            PluginSupport.builder("COMPONENT", PluginSupport.objectId(context))
                    .add("http.status_code", 0)
                    .add("http.response_ms", cost)
                    .add("http.available", 0)
                    .build().forEach(points::add);
            return CollectResult.fail("E4101", "http collection failed: " + ex.getMessage(), cost, points);
        }
    }

    private HttpResponse<String> fetch(CollectContext context) throws Exception {
        String scheme = context.param("scheme", "http");
        int port = context.getPort() == null ? 80 : context.getPort();
        String path = context.param("path", "/nginx_status");
        URI uri = URI.create(scheme + "://" + context.getTarget() + ":" + port + path);
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofMillis(context.getTimeoutMs() == null ? 5000 : context.getTimeoutMs()))
                .GET()
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    List<MetricPoint> parse(String target, String body) {
        PluginSupport.Builder builder = PluginSupport.builder("COMPONENT", target);
        if (body == null) {
            return new ArrayList<>();
        }
        String[] lines = body.split("\\R");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.startsWith("Active connections:")) {
                builder.add("nginx.active_connections", PluginSupport.parseDouble(line.substring(19)));
            } else if (line.startsWith("Reading:")) {
                String[] parts = line.replaceAll("[^0-9 ]", " ").trim().split("\\s+");
                if (parts.length >= 3) {
                    builder.add("nginx.reading", PluginSupport.parseDouble(parts[0]));
                    builder.add("nginx.writing", PluginSupport.parseDouble(parts[1]));
                    builder.add("nginx.waiting", PluginSupport.parseDouble(parts[2]));
                }
            } else if (i + 2 < lines.length && lines[i + 1].contains("server accepts handled requests")) {
                String[] parts = line.split("\\s+");
                if (parts.length >= 3) {
                    builder.add("nginx.accepts", PluginSupport.parseDouble(parts[0]));
                    builder.add("nginx.handled", PluginSupport.parseDouble(parts[1]));
                    builder.add("nginx.requests", PluginSupport.parseDouble(parts[2]));
                }
            }
        }
        return builder.build();
    }
}