package com.gien.monitor.collect.spi;

import com.gien.monitor.common.util.CryptoUtils;
import com.gien.monitor.common.util.JsonUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * Turns the raw JSON stored on a collection task into the parameter map handed to a plugin.
 * Values wrapped as {@code ENC(...)} are decrypted with the configured AES key so that target
 * credentials are never persisted in clear text.
 */
@Slf4j
@Component
public class CollectParamResolver {

    private static final String ENC_PREFIX = "ENC(";
    private static final String ENC_SUFFIX = ")";

    private final String aesKey;

    public CollectParamResolver(@Value("${monitor.crypto.aes-key:}") String aesKey) {
        this.aesKey = aesKey;
    }

    public Map<String, String> resolve(String paramsJson) {
        Map<String, String> resolved = new HashMap<>();
        if (paramsJson == null || paramsJson.isBlank()) {
            return resolved;
        }
        Map<String, Object> raw;
        try {
            raw = JsonUtils.toMap(paramsJson);
        } catch (Exception ex) {
            log.warn("collection task params are not valid json: {}", paramsJson);
            return resolved;
        }
        raw.forEach((key, value) -> resolved.put(key, value == null ? null : plain(String.valueOf(value))));
        return resolved;
    }

    public String encrypt(String plain) {
        requireKey();
        return ENC_PREFIX + CryptoUtils.aesEncrypt(plain, aesKey) + ENC_SUFFIX;
    }

    public boolean isEncrypted(String value) {
        return value != null && value.startsWith(ENC_PREFIX) && value.endsWith(ENC_SUFFIX);
    }

    /** Optional {@code port} parameter, used by plugins that talk to a non-default service port. */
    public Integer port(Map<String, String> params) {
        String raw = params == null ? null : params.get("port");
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(raw.trim());
        } catch (NumberFormatException ex) {
            log.warn("collection task port parameter is not a number: {}", raw);
            return null;
        }
    }

    private String plain(String value) {
        if (!isEncrypted(value)) {
            return value;
        }
        if (aesKey == null || aesKey.isBlank()) {
            log.warn("collection task parameter is encrypted but monitor.crypto.aes-key is not configured");
            return null;
        }
        try {
            return CryptoUtils.aesDecrypt(value.substring(ENC_PREFIX.length(),
                    value.length() - ENC_SUFFIX.length()), aesKey);
        } catch (Exception ex) {
            log.warn("collection task parameter could not be decrypted: {}", ex.getMessage());
            return null;
        }
    }

    private void requireKey() {
        if (aesKey == null || aesKey.isBlank()) {
            throw new IllegalStateException("monitor.crypto.aes-key is not configured");
        }
    }
}