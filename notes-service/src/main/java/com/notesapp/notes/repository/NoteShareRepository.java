package com.notesapp.notes.repository;

import com.notesapp.notes.entity.NoteShareEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface NoteShareRepository extends JpaRepository<NoteShareEntity, UUID> {
    boolean existsByNoteIdAndSharedWithId(UUID noteId, UUID sharedWithId);
    Optional<NoteShareEntity> findByNoteIdAndSharedWithId(UUID noteId, UUID sharedWithId);
    void deleteByNoteIdAndSharedWithId(UUID noteId, UUID sharedWithId);
}
