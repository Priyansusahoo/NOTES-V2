package com.notesapp.notes.enums;

/**
 * Lifecycle status of a note.
 *
 * ACTIVE   — Normal, fully accessible note.
 * ARCHIVED — Soft-hidden by owner, not visible in default listings.
 * DELETED  — Soft-deleted; can be purged by a background job.
 */
public enum NoteStatus {
    ACTIVE,
    ARCHIVED,
    DELETED
}
