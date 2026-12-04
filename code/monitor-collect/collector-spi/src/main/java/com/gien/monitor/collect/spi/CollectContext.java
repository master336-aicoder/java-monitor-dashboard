package com.gien.monitor.collect.spi;

import lombok.Builder;
import lombok.Data;

import java.util.HashMap;
import java.util.Map;

/**
 * Everything a plugin needs to reach one target: addressing, credentials, timeout and free-form
 * parameters declared on the collection task.
 */
@Data
@Builder
public class CollectContext {

    private Long taskId;
    private String runId;
    private String targetType;
    private String target;
    /** Platform entity id (host id or component id) that the collected metrics belong to. */
    private String objectId;
    private Integer port;
    private Integer timeoutMs;
    @Builder.Default
    private Map<String, String> params = new HashMap<>();
    @Builder.Default
    private Map<String, String> credentials = new HashMap<>();

    public String param(String key, String defaultValue) {
        String value = params == null ? null : params.get(key);
        return value == null || value.isBlank() ? defaultValue : value;
    }

    public int intParam(String key, int defaultValue) {
        String value = param(key, null);
        if (value == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ex) {
            return defaultValue;
        }
    }

    public String secret(String key) {
        String value = credentials == null ? null : credentials.get(key);
        if (value != null && !value.isBlank()) {
            return value;
        }
        return param(key, null);
    }
}