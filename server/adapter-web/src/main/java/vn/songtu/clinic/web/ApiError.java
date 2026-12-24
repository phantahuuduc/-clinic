package vn.songtu.clinic.web;

import java.util.Map;

/** Dạng lỗi duy nhất của API (SDS 4.6). Giao diện xử lý theo {@code code}, hiện {@code message}. */
public record ApiError(String code, String message, Map<String, String> fields, Map<String, Object> data, String traceId) { }
