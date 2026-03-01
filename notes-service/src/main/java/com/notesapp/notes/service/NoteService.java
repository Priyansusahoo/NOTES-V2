package com.notesapp.notes.service;

import com.notesapp.notes.dto.NoteDtos.*;
import com.notesapp.notes.entity.NoteEntity;
import com.notesapp.notes.entity.NoteShareEntity;
import com.notesapp.notes.enums.NoteStatus;
import com.notesapp.notes.exception.NoteAccessDeniedException;
import com.notesapp.notes.exception.NoteNotFoundException;
import com.notesapp.notes.repository.NoteRepository;
import com.notesapp.notes.repository.NoteShareRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class NoteService {

    private final NoteRepository      noteRepository;
    private final NoteShareRepository noteShareRepository;

    @PreAuthorize("hasAuthority('ROLE_NOTE_OWNER')")
    @Transactional
    public NoteResponse createNote(CreateNoteRequest request, UUID ownerId, String ownerUsername) {
        NoteEntity note = NoteEntity.builder()
                .title(request.title().strip())
                .content(request.content())
                .ownerId(ownerId)
                .ownerUsername(ownerUsername)
                .shared(request.shared())
                .status(NoteStatus.ACTIVE)
                .build();
        NoteEntity saved = noteRepository.save(note);
        log.info("Note created — id: {}, owner: {}, shared: {}", saved.getId(), ownerUsername, saved.isShared());
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public PagedNotesResponse getMyNotes(UUID ownerId, Pageable pageable) {
        return toPagedResponse(noteRepository.findByOwnerIdAndStatus(ownerId, NoteStatus.ACTIVE, pageable));
    }

    @Transactional(readOnly = true)
    public PagedNotesResponse getAccessibleNotes(UUID userId, boolean isOwner, Pageable pageable) {
        Page<NoteEntity> page = isOwner
                ? noteRepository.findByOwnerIdAndStatus(userId, NoteStatus.ACTIVE, pageable)
                : noteRepository.findNotesAccessibleByViewer(userId, NoteStatus.ACTIVE, pageable);
        return toPagedResponse(page);
    }

    @Transactional(readOnly = true)
    public NoteResponse getNoteById(UUID noteId, UUID requesterId, boolean isOwner) {
        if (isOwner) {
            return toResponse(noteRepository.findByIdAndOwnerIdAndStatusNot(noteId, requesterId, NoteStatus.DELETED)
                    .orElseThrow(() -> new NoteNotFoundException(noteId.toString())));
        }
        return toResponse(noteRepository.findSharedNoteAccessibleByUser(noteId, requesterId, NoteStatus.DELETED)
                .orElseThrow(() -> new NoteAccessDeniedException("Note not found or you do not have access to it.")));
    }

    @PreAuthorize("hasAuthority('ROLE_NOTE_OWNER')")
    @Transactional
    public NoteResponse updateNote(UUID noteId, UpdateNoteRequest request, UUID ownerId) {
        NoteEntity note = noteRepository.findByIdAndOwnerIdAndStatusNot(noteId, ownerId, NoteStatus.DELETED)
                .orElseThrow(() -> new NoteNotFoundException(noteId.toString()));
        note.setTitle(request.title().strip());
        note.setContent(request.content());
        note.setShared(request.shared());
        NoteEntity updated = noteRepository.save(note);
        log.info("Note updated — id: {}, owner: {}", updated.getId(), ownerId);
        return toResponse(updated);
    }

    @PreAuthorize("hasAuthority('ROLE_NOTE_OWNER')")
    @Transactional
    public void deleteNote(UUID noteId, UUID ownerId) {
        NoteEntity note = noteRepository.findByIdAndOwnerIdAndStatusNot(noteId, ownerId, NoteStatus.DELETED)
                .orElseThrow(() -> new NoteNotFoundException(noteId.toString()));
        note.softDelete();
        noteRepository.save(note);
        log.info("Note soft-deleted — id: {}, owner: {}", noteId, ownerId);
    }

    @PreAuthorize("hasAuthority('ROLE_NOTE_OWNER')")
    @Transactional
    public NoteShareResponse shareNote(UUID noteId, ShareNoteRequest request, UUID ownerId) {
        NoteEntity note = noteRepository.findByIdAndOwnerIdAndStatusNot(noteId, ownerId, NoteStatus.DELETED)
                .orElseThrow(() -> new NoteNotFoundException(noteId.toString()));
        if (request.targetUserId().equals(ownerId))
            throw new IllegalArgumentException("You cannot share a note with yourself.");
        if (noteShareRepository.existsByNoteIdAndSharedWithId(noteId, request.targetUserId()))
            throw new IllegalArgumentException("Note is already shared with: " + request.targetUsername());

        NoteShareEntity share = NoteShareEntity.builder()
                .note(note)
                .sharedWithId(request.targetUserId())
                .sharedWithUsername(request.targetUsername())
                .sharedById(ownerId)
                .build();
        NoteShareEntity saved = noteShareRepository.save(share);
        log.info("Note shared — noteId: {}, sharedWith: {}", noteId, request.targetUsername());
        return new NoteShareResponse(saved.getId(), noteId, saved.getSharedWithUsername(), saved.getSharedAt());
    }

    @PreAuthorize("hasAuthority('ROLE_NOTE_OWNER')")
    @Transactional
    public void revokeShare(UUID noteId, UUID targetUserId, UUID ownerId) {
        noteRepository.findByIdAndOwnerIdAndStatusNot(noteId, ownerId, NoteStatus.DELETED)
                .orElseThrow(() -> new NoteNotFoundException(noteId.toString()));
        if (!noteShareRepository.existsByNoteIdAndSharedWithId(noteId, targetUserId))
            throw new IllegalArgumentException("No share record found.");
        noteShareRepository.deleteByNoteIdAndSharedWithId(noteId, targetUserId);
        log.info("Share revoked — noteId: {}, targetUser: {}", noteId, targetUserId);
    }

    @Async("notesTaskExecutor")
    public void logAuditEvent(String action, UUID noteId, String performedBy) {
        log.info("[AUDIT] action={}, noteId={}, performedBy={}", action, noteId, performedBy);
    }

    private NoteResponse toResponse(NoteEntity note) {
        return new NoteResponse(note.getId(), note.getTitle(), note.getContent(),
                note.getOwnerId(), note.getOwnerUsername(), note.isShared(),
                note.getStatus(), note.getCreatedAt(), note.getUpdatedAt());
    }

    private PagedNotesResponse toPagedResponse(Page<NoteEntity> page) {
        return new PagedNotesResponse(page.getContent().stream().map(this::toResponse).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements(),
                page.getTotalPages(), page.isLast());
    }
}
