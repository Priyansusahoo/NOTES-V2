package com.notesapp.notes.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.notesapp.notes.enums.NoteStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * All DTOs for the Notes Service.
 * Organised as nested records inside this class for clean packaging.
 */
public final class NoteDtos {

    private NoteDtos() {}

    // ─── Request DTOs ──────────────────────────────────────────────────────

    @Schema(description = "Create a new note")
    public record CreateNoteRequest(

        @Schema(description = "Note title", example = "Meeting Notes — Q3 Planning")
        @NotBlank(message = "Title is required")
        @Size(min = 1, max = 255, message = "Title must be between 1 and 255 characters")
        String title,

        @Schema(description = "Note content (Markdown supported)", example = "- Discussed roadmap\n- Action items...")
        @NotBlank(message = "Content is required")
        @Size(max = 50000, message = "Content must not exceed 50,000 characters")
        String content,

        @Schema(description = "Whether this note is publicly visible to all authenticated users", defaultValue = "false")
        boolean shared

    ) {}

    @Schema(description = "Update an existing note")
    public record UpdateNoteRequest(

        @Schema(description = "Updated title")
        @NotBlank(message = "Title is required")
        @Size(min = 1, max = 255)
        String title,

        @Schema(description = "Updated content")
        @NotBlank(message = "Content is required")
        @Size(max = 50000)
        String content,

        @Schema(description = "Update sharing status")
        boolean shared

    ) {}

    @Schema(description = "Share a note with a specific user")
    public record ShareNoteRequest(

        @Schema(description = "ID of the user to share with", example = "550e8400-e29b-41d4-a716-446655440000")
        UUID targetUserId,

        @Schema(description = "Username of the user to share with (for display)", example = "alice")
        @NotBlank(message = "Target username is required")
        String targetUsername

    ) {}

    // ─── Response DTOs ─────────────────────────────────────────────────────

    @Schema(description = "Note details")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record NoteResponse(

        @Schema(description = "Note unique identifier")
        UUID id,

        @Schema(description = "Note title")
        String title,

        @Schema(description = "Note content")
        String content,

        @Schema(description = "Owner's user ID")
        UUID ownerId,

        @Schema(description = "Owner's username")
        String ownerUsername,

        @Schema(description = "Whether this note is publicly shared")
        boolean shared,

        @Schema(description = "Note lifecycle status")
        NoteStatus status,

        @Schema(description = "Creation timestamp")
        OffsetDateTime createdAt,

        @Schema(description = "Last update timestamp")
        OffsetDateTime updatedAt

    ) {}

    @Schema(description = "Note share record")
    public record NoteShareResponse(

        @Schema(description = "Share record ID")
        UUID shareId,

        @Schema(description = "Note ID")
        UUID noteId,

        @Schema(description = "User this note was shared with")
        String sharedWithUsername,

        @Schema(description = "When the share was created")
        OffsetDateTime sharedAt

    ) {}

    @Schema(description = "Paginated list of notes")
    public record PagedNotesResponse(

        java.util.List<NoteResponse> content,
        int pageNumber,
        int pageSize,
        long totalElements,
        int totalPages,
        boolean last

    ) {}
}
