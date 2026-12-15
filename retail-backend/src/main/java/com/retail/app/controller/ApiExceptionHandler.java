package com.retail.app.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/**
 * Turns errors from the API into JSON the pages can show: {"message": "..."}.
 *
 * - Business rule errors (the services throw RuntimeException with a message for the user, e.g.
 *   "Anbarda kifayət qədər mal yoxdur!") become HTTP 400 with that message.
 * - Unexpected errors (NullPointerException and other bugs) become HTTP 500 with a general message;
 *   the details go only to the server log, and the 5xx shows up in the API error-rate alert.
 */
@Slf4j
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final String UNEXPECTED = "Gözlənilməz server xətası baş verdi. Zəhmət olmasa yenidən cəhd edin.";

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<Map<String, String>> badCredentials() {
        return body(HttpStatus.UNAUTHORIZED, "İstifadəçi adı və ya şifrə yanlışdır.");
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, String>> accessDenied(AccessDeniedException e) {
        return body(HttpStatus.FORBIDDEN, "Səlahiyyətiniz yoxdur!");
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> withStatus(ResponseStatusException e) {
        String reason = e.getReason() != null ? e.getReason() : e.getStatusCode().toString();
        return body(HttpStatus.valueOf(e.getStatusCode().value()), reason);
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Map<String, String>> runtime(RuntimeException e) {
        if (isBusinessError(e)) {
            return body(HttpStatus.BAD_REQUEST, e.getMessage());
        }
        log.error("Unexpected error", e);
        return body(HttpStatus.INTERNAL_SERVER_ERROR, UNEXPECTED);
    }

    /** The services signal rule violations with a plain RuntimeException (or IllegalArgument/State) and a message. */
    private static boolean isBusinessError(RuntimeException e) {
        Class<?> type = e.getClass();
        boolean ruleType = type == RuntimeException.class
                || type == IllegalArgumentException.class
                || type == IllegalStateException.class;
        return ruleType && e.getMessage() != null && !e.getMessage().isBlank();
    }

    private static ResponseEntity<Map<String, String>> body(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("message", message));
    }
}
