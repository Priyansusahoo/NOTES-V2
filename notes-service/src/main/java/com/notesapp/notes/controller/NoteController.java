package com.notesapp.notes.controller;

import com.notesapp.notes.dto.NoteDtos.*;
import com.notesapp.notes.security.AuthenticatedUser;
import com.notesapp.notes.service.NoteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/notes")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Notes", description = "Note management — CRUD and sharing")
@SecurityRequirement(name = "bearerAuth")
public class NoteController {

    private final NoteService       noteService;
    private final AuthenticatedUser authenticatedUser;

    @Operation(summary = "Create a note", description = "ROLE_NOTE_OWNER required.")
    @PostMapping
    public ResponseEntity<NoteResponse> createNote(@Valid @RequestBody CreateNoteRequest request,
                                                    Authentication authentication) {
        UUID userId = authenticatedUser.getId(authentication);
        String username = authenticatedUser.getUsername(authentication);
        NoteResponse note = noteService.createNote(request, userId, username);
        noteService.logAuditEvent("CREATE", note.id(), username);
        return ResponseEntity.status(HttpStatus.CREATED).body(note);
    }

    @Operation(summary = "Get my notes")
    @GetMapping("/my")
    public ResponseEntity<PagedNotesResponse> getMyNotes(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        return ResponseEntity.ok(noteService.getMyNotes(authenticatedUser.getId(authentication), pageable));
    }

    @Operation(summary = "Get all notes accessible to the current user")
    @GetMapping
    public ResponseEntity<PagedNotesResponse> getAccessibleNotes(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        return ResponseEntity.ok(noteService.getAccessibleNotes(
                authenticatedUser.getId(authentication),
                authenticatedUser.isNoteOwner(authentication),
                pageable));
    }

    @Operation(summary = "Get note by ID")
    @GetMapping("/{id}")
    public ResponseEntity<NoteResponse> getNoteById(@PathVariable UUID id, Authentication authentication) {
        return ResponseEntity.ok(noteService.getNoteById(
                id, authenticatedUser.getId(authentication), authenticatedUser.isNoteOwner(authentication)));
    }

    @Operation(summary = "Update a note", description = "ROLE_NOTE_OWNER required. Own notes only.")
    @PutMapping("/{id}")
    public ResponseEntity<NoteResponse> updateNote(@PathVariable UUID id,
                                                    @Valid @RequestBody UpdateNoteRequest request,
                                                    Authentication authentication) {
        UUID userId = authenticatedUser.getId(authentication);
        NoteResponse updated = noteService.updateNote(id, request, userId);
        noteService.logAuditEvent("UPDATE", id, authenticatedUser.getUsername(authentication));
        return ResponseEntity.ok(updated);
    }

    @Operation(summary = "Soft-delete a note", description = "ROLE_NOTE_OWNER required. Own notes only.")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteNote(@PathVariable UUID id, Authentication authentication) {
        UUID userId = authenticatedUser.getId(authentication);
        noteService.deleteNote(id, userId);
        noteService.logAuditEvent("DELETE", id, authenticatedUser.getUsername(authentication));
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Share a note with a user", description = "ROLE_NOTE_OWNER required.")
    @PostMapping("/{id}/shares")
    public ResponseEntity<NoteShareResponse> shareNote(@PathVariable UUID id,
                                                        @Valid @RequestBody ShareNoteRequest request,
                                                        Authentication authentication) {
        UUID ownerId = authenticatedUser.getId(authentication);
        return ResponseEntity.status(HttpStatus.CREATED).body(noteService.shareNote(id, request, ownerId));
    }

    @Operation(summary = "Revoke share access", description = "ROLE_NOTE_OWNER required.")
    @DeleteMapping("/{id}/shares/{targetUserId}")
    public ResponseEntity<Void> revokeShare(@PathVariable UUID id, @PathVariable UUID targetUserId,
                                             Authentication authentication) {
        noteService.revokeShare(id, targetUserId, authenticatedUser.getId(authentication));
        return ResponseEntity.noContent().build();
    }
}
