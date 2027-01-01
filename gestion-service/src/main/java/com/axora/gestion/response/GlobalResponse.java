package com.axora.gestion.response;

import lombok.Getter;

import java.util.List;

@Getter
public class GlobalResponse<T> {

    private final T data;
    private final List<ErrorItem> errors;
    private final String status;

    // SUCCESS RESPONSE
    public GlobalResponse(T data) {
        this.data = data;
        this.errors = null;
        this.status = "success";
    }

    // ERROR RESPONSE
    private GlobalResponse(List<ErrorItem> errors, boolean error) {
        this.data = null;
        this.errors = errors;
        this.status = "error";
    }

    public static <T> GlobalResponse<T> error(String message) {
        return new GlobalResponse<>(
                List.of(new ErrorItem(message)),
                true
        );
    }

    public static <T> GlobalResponse<T> error(List<ErrorItem> errors) {
        return new GlobalResponse<>(errors, true);
    }

    public record ErrorItem(String message) {}
}