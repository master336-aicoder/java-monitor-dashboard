package com.gien.monitor.common.exception;

public enum ErrorCode {

    OK("0", "success", 200),

    A0001("A0001", "invalid parameter", 400),
    A0002("A0002", "unauthorized", 401),
    A0003("A0003", "forbidden", 403),
    A0004("A0004", "resource not found", 404),
    A0005("A0005", "method not allowed", 405),
    A0006("A0006", "conflict", 409),
    A0007("A0007", "unsupported media type", 415),
    A0008("A0008", "too many requests", 429),
    A0009("A0009", "validation failed", 400),

    A1001("A1001", "host not found", 404),
    A1002("A1002", "host already exists", 409),
    A1003("A1003", "host is referenced by tasks", 409),
    A1004("A1004", "host unreachable", 502),

    A2001("A2001", "metric definition not found", 404),
    A2002("A2002", "metric query range too large", 400),
    A2003("A2003", "metric query unsupported aggregation", 400),

    A3001("A3001", "collect task not found", 404),
    A3002("A3002", "collect task running", 409),
    A3003("A3003", "collector plugin not found", 404),
    A3004("A3004", "connection test failed", 502),

    A4001("A4001", "alert rule not found", 404),
    A4002("A4002", "alert event not found", 404),
    A4003("A4003", "alert rule expression invalid", 400),
    A4004("A4004", "notify channel not found", 404),
    A4005("A4005", "alert silence not found", 404),
    A4006("A4006", "notification not found", 404),

    A5001("A5001", "user not found", 404),
    A5002("A5002", "user disabled", 403),
    A5003("A5003", "bad credentials", 401),
    A5004("A5004", "token expired", 401),
    A5005("A5005", "internal error", 500),
    A5006("A5006", "account locked", 423),
    A5007("A5007", "password policy violated", 400);

    private final String code;
    private final String message;
    private final int httpStatus;

    ErrorCode(String code, String message, int httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }

    public String code() {
        return code;
    }

    public String message() {
        return message;
    }

    public int httpStatus() {
        return httpStatus;
    }
}
