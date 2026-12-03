package com.gien.monitor.common.constant;

public final class Constants {

    private Constants() {
    }

    public static final String TRACE_ID_HEADER = "X-Trace-Id";
    public static final String IDEMPOTENCY_HEADER = "Idempotency-Key";
    public static final String TRACE_MDC_KEY = "traceId";

    public static final String TOKEN_HEADER = "Authorization";
    public static final String TOKEN_PREFIX = "Bearer ";

    public static final String REDIS_SESSION_PREFIX = "monitor:session:";
    public static final String REDIS_REVOKE_PREFIX = "monitor:revoke:";
    public static final String REDIS_METRIC_LATEST = "monitor:metric:latest";
    public static final String REDIS_CAPTCHA_PREFIX = "monitor:captcha:";
    public static final String REDIS_IDEMPOTENT_PREFIX = "monitor:idem:";

    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_OPS = "OPS";
    public static final String ROLE_VIEWER = "VIEWER";

    public static final String STATUS_ENABLED = "ENABLED";
    public static final String STATUS_DISABLED = "DISABLED";
}
