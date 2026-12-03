package com.gien.monitor.collect.spi;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Component
public class PluginRegistry {

    private final Map<String, CollectorPlugin> plugins = new LinkedHashMap<>();

    public PluginRegistry(List<CollectorPlugin> discovered) {
        List<CollectorPlugin> sorted = new ArrayList<>(discovered);
        sorted.sort(Comparator.comparing(CollectorPlugin::code));
        for (CollectorPlugin plugin : sorted) {
            CollectorPlugin previous = plugins.put(plugin.code(), plugin);
            if (previous != null) {
                log.warn("duplicate collector plugin code {}: {} replaces {}", plugin.code(),
                        plugin.getClass().getName(), previous.getClass().getName());
            }
        }
        log.info("registered {} collector plugins: {}", plugins.size(), plugins.keySet());
    }

    public Optional<CollectorPlugin> find(String code) {
        return Optional.ofNullable(plugins.get(code));
    }

    public CollectorPlugin require(String code) {
        CollectorPlugin plugin = plugins.get(code);
        if (plugin == null) {
            throw new IllegalArgumentException("collector plugin not found: " + code);
        }
        return plugin;
    }

    public List<CollectorPlugin> all() {
        return List.copyOf(plugins.values());
    }

    public List<Map<String, String>> describe() {
        List<Map<String, String>> rows = new ArrayList<>();
        for (CollectorPlugin plugin : plugins.values()) {
            rows.add(Map.of("code", plugin.code(), "name", plugin.name(), "targetType", plugin.targetType()));
        }
        return rows;
    }
}