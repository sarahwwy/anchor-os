package com.anchoros.common;

import java.time.Instant;

/**
 * 统一 API 响应封装。
 */
public record ApiResponse<T>(
        int code,
        String message,
        T data,
        Instant timestamp
) {
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(0, "ok", data, Instant.now());
    }

    public static ApiResponse<Void> ok() {
        return new ApiResponse<>(0, "ok", null, Instant.now());
    }

    public static ApiResponse<Void> error(int code, String message) {
        return new ApiResponse<>(code, message, null, Instant.now());
    }
}
