package com.notesapp.auth.enums;

/**
 * Application roles.
 *
 * ROLE_NOTE_OWNER  — Default role assigned at registration.
 *                    Full CRUD on the user's own notes.
 *                    Can mark notes as shared to grant viewer access.
 *
 * ROLE_NOTE_VIEWER — Granted when another user shares a note.
 *                    Read-only on notes explicitly shared with this user.
 *
 * Spring Security expects the "ROLE_" prefix when using hasRole().
 * e.g., hasRole("NOTE_OWNER") matches authority "ROLE_NOTE_OWNER"
 */
public enum Role {

    ROLE_NOTE_OWNER("Full control over own notes — create, edit, delete, share"),
    ROLE_NOTE_VIEWER("Read-only access to notes explicitly shared with this user");

    private final String description;

    Role(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }

    /** Returns the authority string without the ROLE_ prefix (for hasRole() checks). */
    public String authority() {
        return this.name();
    }
}
