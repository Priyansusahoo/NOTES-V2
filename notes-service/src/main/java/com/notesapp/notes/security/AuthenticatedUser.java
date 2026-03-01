package com.notesapp.notes.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Helper to extract user identity from the JWT-backed Authentication object.
 *
 * The JWT principal contains:
 *   - sub:      user UUID (from auth-service)
 *   - username: human-readable username
 *   - roles:    list of role strings
 *
 * Usage in controllers/services:
 *   UUID userId = authenticatedUser.getId(authentication);
 *   String username = authenticatedUser.getUsername(authentication);
 */
@Component
public class AuthenticatedUser {

    /** Returns the user's UUID from the JWT "sub" claim. */
    public UUID getId(Authentication authentication) {
        Jwt jwt = (Jwt) authentication.getPrincipal();
        return UUID.fromString(jwt.getSubject());
    }

    /** Returns the username from the JWT "username" custom claim. */
    public String getUsername(Authentication authentication) {
        return authentication.getName();  // Set by setPrincipalClaimName("username") in SecurityConfig
    }

    /** Checks if the authenticated user has a specific authority. */
    public boolean hasAuthority(Authentication authentication, String authority) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals(authority));
    }

    public boolean isNoteOwner(Authentication authentication) {
        return hasAuthority(authentication, "ROLE_NOTE_OWNER");
    }
}
