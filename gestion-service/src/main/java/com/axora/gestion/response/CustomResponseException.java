package com.axora.gestion.response;

import lombok.Getter;

@Getter
public class CustomResponseException extends RuntimeException {

    private final int code;

    public CustomResponseException(int code, String message) {
        super(message);
        this.code = code;
    }

    public static CustomResponseException resourceNotFound(String message) {
        return new CustomResponseException(404, message);
    }

    public static CustomResponseException resourceAlreadyExists(String message) {
        return new CustomResponseException(409, message);
    }

    public static CustomResponseException badCredentials() {
        return new CustomResponseException(
                401,
                "Invalid email or password"
        );
    }

    public static CustomResponseException badRequest(String message) {
        return new CustomResponseException(400, message);
    }

    public static CustomResponseException unauthorized(String message) {
        return new CustomResponseException(401, message);
    }

    public static CustomResponseException forbidden(String message) {
        return new CustomResponseException(403, message);
    }
}