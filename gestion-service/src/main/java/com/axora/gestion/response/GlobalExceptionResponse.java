package com.axora.gestion.response;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.security.access.AccessDeniedException;

@RestControllerAdvice
public class GlobalExceptionResponse {

    // CUSTOM EXCEPTION
    @ExceptionHandler(CustomResponseException.class)
    public ResponseEntity<GlobalResponse<Void>> handleCustomException(
            CustomResponseException exception
    ) {

        return ResponseEntity
                .status(exception.getCode())
                .body(GlobalResponse.error(exception.getMessage()));
    }

    // VALIDATION EXCEPTION
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<GlobalResponse<Void>> handleValidationException(
            MethodArgumentNotValidException exception
    ) {

        var errors = exception.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> new GlobalResponse.ErrorItem(
                        error.getDefaultMessage()
                ))
                .toList();

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(GlobalResponse.error(errors));
    }

    // ACCESS DENIED
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<GlobalResponse<Void>> handleAccessDenied(
            AccessDeniedException exception
    ) {

        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(GlobalResponse.error(exception.getMessage()));
    }

    // GENERAL EXCEPTION
    @ExceptionHandler(Exception.class)
    public ResponseEntity<GlobalResponse<Void>> handleGeneralException(
            Exception exception
    ) {

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(GlobalResponse.error("Internal server error"));
    }
}