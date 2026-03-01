package com.notesapp.auth.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Value;

import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;

/**
 * DTOs for the auth service.
 * Using Java Records (immutable by design) for response DTOs.
 * Using @Value (Lombok) for immutable request DTOs with validation.
 */
public final class AuthDtos {

    private AuthDtos() {}

    // ─── Request DTOs ──────────────────────────────────────────────────────

    @Schema(description = "User registration payload")
    public record RegisterRequest(

        @Schema(description = "Unique username (3–50 characters, alphanumeric + underscore)",
                example = "john_doe")
        @NotBlank(message = "Username is required")
        @Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters")
        @Pattern(regexp = "^[a-zA-Z0-9_]+$", message = "Username may only contain letters, digits, and underscores")
        String username,

        @Schema(description = "Valid email address", example = "john@example.com")
        @NotBlank(message = "Email is required")
        @Email(message = "Must be a valid email address")
        @Size(max = 255)
        String email,

        @Schema(description = "Password (min 8 characters, must include uppercase, lowercase, digit, special char)",
                example = "S3cure!Pass")
        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
        @Pattern(
            regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&_\\-#])[A-Za-z\\d@$!%*?&_\\-#]{8,}$",
            message = "Password must contain at least one uppercase letter, one lowercase letter, one digit, and one special character"
        )
        String password,

        @Schema(description = "Optional full name", example = "John Doe")
        @Size(max = 100, message = "Full name must not exceed 100 characters")
        String fullName

    ) {}

    @Schema(description = "Login credentials")
    public record LoginRequest(

        @Schema(description = "Username", example = "john_doe")
        @NotBlank(message = "Username is required")
        String username,

        @Schema(description = "Password", example = "S3cure!Pass")
        @NotBlank(message = "Password is required")
        String password

    ) {}

    // ─── Response DTOs ─────────────────────────────────────────────────────

    @Schema(description = "Registered user details")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record UserResponse(

        @Schema(description = "User's unique identifier")
        UUID id,

        @Schema(description = "Username")
        String username,

        @Schema(description = "Email address")
        String email,

        @Schema(description = "Full name")
        String fullName,

        @Schema(description = "Assigned roles")
        Set<String> roles,

        @Schema(description = "Account creation timestamp")
        OffsetDateTime createdAt

    ) {}

    @Schema(description = "Simple success message response")
    public record MessageResponse(

        @Schema(description = "Human-readable message")
        String message

    ) {}
}
