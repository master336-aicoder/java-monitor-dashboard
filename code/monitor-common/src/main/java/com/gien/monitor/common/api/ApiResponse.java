package com.gien.monitor.common.api;

import com.gien.monitor.common.exception.ErrorCode;
import com.gien.monitor.common.trace.TraceContext;

public record ApiResponse<T>(String code, String message, T data, String traceId, long timestamp) {

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(ErrorCode.OK.code(), ErrorCode.OK.message(), data, TraceContext.get(), System.currentTimeMillis());
    }

    public static ApiResponse<Void> ok() {
        return ok(null);
    }

    public static <T> ApiResponse<T> fail(ErrorCode code, String message) {
        String msg = message == null ? code.message() : message;
        return new ApiResponse<>(code.code(), msg, null, TraceContext.get(), System.currentTimeMillis());
    }
}
