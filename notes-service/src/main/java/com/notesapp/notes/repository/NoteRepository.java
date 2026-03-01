package com.notesapp.notes.repository;

import com.notesapp.notes.entity.NoteEntity;
import com.notesapp.notes.enums.NoteStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface NoteRepository extends JpaRepository<NoteEntity, UUID> {

    Page<NoteEntity> findByOwnerIdAndStatus(UUID ownerId, NoteStatus status, Pageable pageable);

    Page<NoteEntity> findByIsSharedTrueAndStatus(NoteStatus status, Pageable pageable);

    @Query("""
        SELECT DISTINCT n FROM NoteEntity n
        LEFT JOIN n.shares s
        WHERE n.status = :status
          AND (n.isShared = true OR s.sharedWithId = :userId)
        """)
    Page<NoteEntity> findNotesAccessibleByViewer(
            @Param("userId") UUID userId,
            @Param("status") NoteStatus status,
            Pageable pageable);

    Optional<NoteEntity> findByIdAndOwnerIdAndStatusNot(UUID id, UUID ownerId, NoteStatus status);

    @Query("""
        SELECT n FROM NoteEntity n
        LEFT JOIN n.shares s
        WHERE n.id = :noteId
          AND n.status != :excludeStatus
          AND (n.isShared = true OR s.sharedWithId = :userId)
        """)
    Optional<NoteEntity> findSharedNoteAccessibleByUser(
            @Param("noteId") UUID noteId,
            @Param("userId") UUID userId,
            @Param("excludeStatus") NoteStatus excludeStatus);
}
