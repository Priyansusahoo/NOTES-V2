package com.notesapp.auth.controller;

import com.notesapp.auth.dto.AuthDtos.RegisterRequest;
import com.notesapp.auth.dto.AuthDtos.UserResponse;
import com.notesapp.auth.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Users", description = "User registration and profile management")
public class UserController {

    private final UserService userService;

    // ─── POST /api/users/register ────────────────────────────────────────────

    @Operation(
        summary = "Register a new user",
        description = """
            Creates a new user account. 
            The user is automatically assigned **ROLE_NOTE_OWNER** — 
            granting full control over their own notes.
            
            After registration, obtain an access token via:
            `POST /oauth2/token` with `grant_type=password`
            """
    )
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "User registered successfully"),
        @ApiResponse(responseCode = "400", description = "Validation failed",
                     content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(responseCode = "409", description = "Username or email already taken",
                     content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        log.info("Registration request for username: {}", request.username());
        UserResponse user = userService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(user);
    }

    // ─── GET /api/users/me ───────────────────────────────────────────────────

    @Operation(
        summary = "Get current user's profile",
        description = "Returns the profile of the currently authenticated user. Requires a valid Bearer token."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Profile returned"),
        @ApiResponse(responseCode = "401", description = "Missing or invalid token")
    })
    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(@AuthenticationPrincipal Jwt jwt) {
        String username = jwt.getClaimAsString("username");
        log.debug("Profile requested by: {}", username);
        return ResponseEntity.ok(userService.getUserByUsername(username));
    }

    // ─── GET /api/users/{id} ─────────────────────────────────────────────────

    @Operation(summary = "Get a user by ID")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "User found"),
        @ApiResponse(responseCode = "404", description = "User not found")
    })
    @GetMapping("/{id}")
    public ResponseEntity<UserResponse> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(userService.getUserById(id));
    }
}
