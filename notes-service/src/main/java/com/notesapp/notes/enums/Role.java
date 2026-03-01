package com.notesapp.notes.enums;

/**
 * Mirrors auth-service Role enum.
 * Roles are embedded in the JWT by the auth server's token customizer.
 *
 * Used in @PreAuthorize expressions:
 *   @PreAuthorize("hasAuthority('ROLE_NOTE_OWNER')")
 */
public enum Role {
    ROLE_NOTE_OWNER,
    ROLE_NOTE_VIEWER;

    public String authority() {
        return this.name();
    }
}
