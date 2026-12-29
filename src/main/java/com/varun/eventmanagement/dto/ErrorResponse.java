package com.varun.eventmanagement.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Standardized RFC 7807-compatible error response representation.
 *
 * Example JSON:
 * {
 *   "status": 400,
 *   "title": "Validation Failed",
 *   "detail": "One or more request fields are invalid",
 *   "fieldErrors": { "title": "must not be blank" },
 *   "path": "/api/events",
 *   "timestamp": "2026-10-28T20:20:00"
 * }
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ErrorResponse {

    private int status;
    private String title;
    private String detail;
    private String error;   // Alias for title for backwards compatibility
    private String message; // Alias for detail for backwards compatibility
    private String path;
    private Map<String, String> fieldErrors;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime timestamp;

    public ErrorResponse(int status, String title, String detail) {
        this.status = status;
        this.title = title;
        this.error = title;
        this.detail = detail;
        this.message = detail;
        this.timestamp = LocalDateTime.now();
    }

    public ErrorResponse(int status, String title, String detail, String path) {
        this(status, title, detail);
        this.path = path;
    }

    public ErrorResponse(int status, String title, String detail, Map<String, String> fieldErrors, String path) {
        this(status, title, detail, path);
        this.fieldErrors = fieldErrors;
    }

    public ErrorResponse(int status, String title, String detail, Map<String, String> fieldErrors) {
        this(status, title, detail, (String) null);
        this.fieldErrors = fieldErrors;
    }
}
