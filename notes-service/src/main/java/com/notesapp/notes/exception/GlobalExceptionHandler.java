package com.notesapp.notes.exception;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;
import java.time.Instant;
import java.util.Map;
import java.util.stream.Collectors;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    private static final String ERROR_BASE_URI = "https://notesapp.com/errors/";

    @ExceptionHandler(NoteNotFoundException.class)
    public ProblemDetail handleNoteNotFound(NoteNotFoundException ex, HttpServletRequest req) {
        log.warn("Note not found — request: {}", req.getRequestURI());
        return build(HttpStatus.NOT_FOUND, "note-not-found", "Note Not Found", ex.getMessage(), req.getRequestURI());
    }

    @ExceptionHandler(NoteAccessDeniedException.class)
    public ProblemDetail handleNoteAccessDenied(NoteAccessDeniedException ex, HttpServletRequest req) {
        log.warn("Note access denied for {}: {}", req.getRequestURI(), ex.getMessage());
        return build(HttpStatus.FORBIDDEN, "note-access-denied", "Access Denied", ex.getMessage(), req.getRequestURI());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException ex, HttpServletRequest req) {
        log.warn("Access denied at {}", req.getRequestURI());
        return build(HttpStatus.FORBIDDEN, "access-denied", "Access Denied",
                "You do not have permission to perform this action.", req.getRequestURI());
    }

    @ExceptionHandler(AuthenticationException.class)
    public ProblemDetail handleAuth(AuthenticationException ex, HttpServletRequest req) {
        return build(HttpStatus.UNAUTHORIZED, "authentication-required", "Authentication Required",
                "A valid Bearer token is required.", req.getRequestURI());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex, HttpServletRequest req) {
        Map<String, String> fieldErrors = ex.getBindingResult().getFieldErrors().stream()
                .collect(Collectors.toMap(FieldError::getField, FieldError::getDefaultMessage, (e, r) -> e));
        ProblemDetail problem = build(HttpStatus.BAD_REQUEST, "validation-failed",
                "Validation Failed", "One or more fields failed validation.", req.getRequestURI());
        problem.setProperty("fieldErrors", fieldErrors);
        return problem;
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception ex, HttpServletRequest req) {
        log.error("Unexpected error at {}", req.getRequestURI(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "internal-error", "Internal Server Error",
                "An unexpected error occurred.", req.getRequestURI());
    }

    private ProblemDetail build(HttpStatus status, String code, String title, String detail, String instance) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(status, detail);
        p.setType(URI.create(ERROR_BASE_URI + code));
        p.setTitle(title);
        p.setInstance(URI.create(instance));
        p.setProperty("timestamp", Instant.now().toString());
        return p;
    }
}
