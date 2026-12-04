package com.gien.monitor.collect.plugin;

import com.gien.monitor.collect.spi.CollectContext;
import com.gien.monitor.collect.spi.CollectResult;
import com.gien.monitor.collect.spi.CollectorPlugin;
import com.gien.monitor.common.metric.MetricPoint;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Redis collector speaking the RESP protocol directly, so no client dependency is required.
 */
@Slf4j
@Component
public class RedisPlugin implements CollectorPlugin {

    @Override
    public String code() {
        return "redis";
    }

    @Override
    public String name() {
        return "Redis Collector";
    }

    @Override
    public String targetType() {
        return "REDIS";
    }

    @Override
    public boolean testConnection(CollectContext context) {
        try {
            return !info(context).isEmpty();
        } catch (Exception ex) {
            return false;
        }
    }

    @Override
    public CollectResult collect(CollectContext context) {
        long started = System.currentTimeMillis();
        try {
            Map<String, String> info = info(context);
            if (info.isEmpty()) {
                return CollectResult.fail("E4301", "empty redis info response", 0);
            }
            List<MetricPoint> points = toPoints(PluginSupport.objectId(context), info);
            return CollectResult.ok(points, System.currentTimeMillis() - started);
        } catch (Exception ex) {
            return CollectResult.fail("E4302", "redis collection failed: " + ex.getMessage(),
                    System.currentTimeMillis() - started);
        }
    }

    private List<MetricPoint> toPoints(String target, Map<String, String> info) {
        PluginSupport.Builder builder = PluginSupport.builder("COMPONENT", target);
        builder.add("redis.used_memory_mb", mb(info.get("used_memory")));
        builder.add("redis.used_memory_rss_mb", mb(info.get("used_memory_rss")));
        builder.add("redis.connected_clients", PluginSupport.parseDouble(info.get("connected_clients")));
        builder.add("redis.blocked_clients", PluginSupport.parseDouble(info.get("blocked_clients")));
        builder.add("redis.rejected_connections", PluginSupport.parseDouble(info.get("rejected_connections")));
        builder.add("redis.ops_per_sec", PluginSupport.parseDouble(info.get("instantaneous_ops_per_sec")));
        builder.add("redis.evicted_keys", PluginSupport.parseDouble(info.get("evicted_keys")));
        builder.add("redis.expired_keys", PluginSupport.parseDouble(info.get("expired_keys")));
        builder.add("redis.uptime_sec", PluginSupport.parseDouble(info.get("uptime_in_seconds")));
        double hits = num(info.get("keyspace_hits"));
        double misses = num(info.get("keyspace_misses"));
        if (hits + misses > 0) {
            builder.add("redis.hit_rate_pct", hits / (hits + misses) * 100.0);
        }
        double maxMemory = num(info.get("maxmemory"));
        if (maxMemory > 0) {
            builder.add("redis.memory_usage_pct", num(info.get("used_memory")) / maxMemory * 100.0);
        }
        builder.add("redis.role_master", "master".equalsIgnoreCase(info.getOrDefault("role", "master")) ? 1 : 0);
        for (Map.Entry<String, String> entry : info.entrySet()) {
            if (entry.getKey().startsWith("db")) {
                builder.add("redis." + entry.getKey() + "_keys", PluginSupport.parseDouble(
                        entry.getValue().replaceAll(".*keys=([0-9]+).*", "$1")));
            }
        }
        return new ArrayList<>(builder.build());
    }

    private double num(String value) {
        Double parsed = PluginSupport.parseDouble(value);
        return parsed == null ? 0 : parsed;
    }

    /** Converts a byte counter reported by Redis INFO into megabytes. */
    private double mb(String value) {
        return num(value) / 1024.0 / 1024.0;
    }

    private Map<String, String> info(CollectContext context) throws Exception {
        int port = context.getPort() == null ? 6379 : context.getPort();
        int timeout = context.getTimeoutMs() == null ? 5000 : context.getTimeoutMs();
        Map<String, String> result = new LinkedHashMap<>();
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(context.getTarget(), port), timeout);
            socket.setSoTimeout(timeout);
            OutputStream out = new BufferedOutputStream(socket.getOutputStream());
            InputStream in = new BufferedInputStream(socket.getInputStream());
            String password = context.secret("password");
            if (password != null && !password.isBlank()) {
                writeCommand(out, "AUTH", password);
                readLine(in);
            }
            writeCommand(out, "INFO");
            int header = in.read();
            if (header == '-') {
                throw new IllegalStateException("redis error: " + readLine(in));
            }
            String bulkHeader = readLine(in);
            int length = Integer.parseInt(bulkHeader.trim());
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int remaining = length;
            while (remaining > 0) {
                int read = in.read(buffer, 0, Math.min(buffer.length, remaining));
                if (read < 0) {
                    break;
                }
                body.write(buffer, 0, read);
                remaining -= read;
            }
            for (String line : body.toString(StandardCharsets.UTF_8).split("\\R")) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                int idx = trimmed.indexOf(':');
                if (idx > 0) {
                    result.put(trimmed.substring(0, idx), trimmed.substring(idx + 1));
                }
            }
        }
        return result;
    }

    private void writeCommand(OutputStream out, String... args) throws Exception {
        StringBuilder builder = new StringBuilder("*").append(args.length).append("\r\n");
        for (String arg : args) {
            builder.append('$').append(arg.getBytes(StandardCharsets.UTF_8).length).append("\r\n")
                    .append(arg).append("\r\n");
        }
        out.write(builder.toString().getBytes(StandardCharsets.UTF_8));
        out.flush();
    }

    private String readLine(InputStream in) throws Exception {
        StringBuilder builder = new StringBuilder();
        int ch;
        while ((ch = in.read()) != -1) {
            if (ch == '\r') {
                in.read();
                break;
            }
            builder.append((char) ch);
        }
        return builder.toString();
    }
}