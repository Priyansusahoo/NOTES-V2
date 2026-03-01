package com.notesapp.auth.exception;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;
import java.time.Instant;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Centralized exception handler.
 *
 * Uses RFC 7807 ProblemDetail format — industry standard for REST API errors.
 * Response shape:
 * {
 *   "type":     "https://notesapp.com/errors/user-already-exists",
 *   "title":    "User Already Exists",
 *   "status":   409,
 *   "detail":   "Username 'john' is already taken",
 *   "instance": "/api/users/register",
 *   "timestamp": "2024-01-01T00:00:00Z"
 * }
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    private static final String ERROR_BASE_URI = "https://notesapp.com/errors/";

    @ExceptionHandler(UserAlreadyExistsException.class)
    public ProblemDetail handleUserAlreadyExists(UserAlreadyExistsException ex,
                                                  HttpServletRequest request) {
        log.warn("Registration conflict at {}: {}", request.getRequestURI(), ex.getMessage());
        return buildProblem(HttpStatus.CONFLICT, "user-already-exists", "User Already Exists",
                ex.getMessage(), request.getRequestURI());
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleNotFound(ResourceNotFoundException ex,
                                         HttpServletRequest request) {
        log.warn("Resource not found at {}: {}", request.getRequestURI(), ex.getMessage());
        return buildProblem(HttpStatus.NOT_FOUND, "resource-not-found", "Resource Not Found",
                ex.getMessage(), request.getRequestURI());
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ProblemDetail handleBadCredentials(BadCredentialsException ex,
                                               HttpServletRequest request) {
        // Intentionally vague — don't reveal whether username or password was wrong
        log.warn("Failed authentication attempt at {}", request.getRequestURI());
        return buildProblem(HttpStatus.UNAUTHORIZED, "invalid-credentials", "Authentication Failed",
                "Invalid username or password.", request.getRequestURI());
    }

    @ExceptionHandler(DisabledException.class)
    public ProblemDetail handleDisabled(DisabledException ex, HttpServletRequest request) {
        log.warn("Disabled account login attempt at {}", request.getRequestURI());
        return buildProblem(HttpStatus.FORBIDDEN, "account-disabled", "Account Disabled",
                "Your account has been disabled. Contact support.", request.getRequestURI());
    }

    @ExceptionHandler(LockedException.class)
    public ProblemDetail handleLocked(LockedException ex, HttpServletRequest request) {
        log.warn("Locked account login attempt at {}", request.getRequestURI());
        return buildProblem(HttpStatus.FORBIDDEN, "account-locked", "Account Locked",
                "Your account is temporarily locked. Try again later.", request.getRequestURI());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex,
                                           HttpServletRequest request) {
        Map<String, String> fieldErrors = ex.getBindingResult().getFieldErrors().stream()
                .collect(Collectors.toMap(FieldError::getField, FieldError::getDefaultMessage,
                        (existing, replacement) -> existing));

        log.warn("Validation failed at {}: {}", request.getRequestURI(), fieldErrors);
        ProblemDetail problem = buildProblem(HttpStatus.BAD_REQUEST, "validation-failed",
                "Validation Failed", "One or more fields failed validation.",
                request.getRequestURI());
        problem.setProperty("fieldErrors", fieldErrors);
        return problem;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleIllegalArgument(IllegalArgumentException ex,
                                                HttpServletRequest request) {
        log.warn("Illegal argument at {}: {}", request.getRequestURI(), ex.getMessage());
        return buildProblem(HttpStatus.BAD_REQUEST, "invalid-argument", "Invalid Argument",
                ex.getMessage(), request.getRequestURI());
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unexpected error at {}", request.getRequestURI(), ex);
        return buildProblem(HttpStatus.INTERNAL_SERVER_ERROR, "internal-error",
                "Internal Server Error",
                "An unexpected error occurred. Please try again later.",
                request.getRequestURI());
    }

    // ─── Helper ─────────────────────────────────────────────────────────────

    private ProblemDetail buildProblem(HttpStatus status, String errorCode,
                                        String title, String detail, String instance) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(ERROR_BASE_URI + errorCode));
        problem.setTitle(title);
        problem.setInstance(URI.create(instance));
        problem.setProperty("timestamp", Instant.now().toString());
        return problem;
    }
}
