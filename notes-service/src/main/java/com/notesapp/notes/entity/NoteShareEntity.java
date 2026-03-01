package com.notesapp.notes.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Records that a note owner has shared a specific note with a specific viewer.
 *
 * This is the mechanism for ROLE_NOTE_VIEWER access — when a note owner
 * calls `POST /notes/{id}/shares`, a row is added here granting that
 * user viewer access to this particular note.
 */
@Entity
@Table(
    name = "note_shares",
    uniqueConstraints = @UniqueConstraint(
        name = "uq_note_share",
        columnNames = {"note_id", "shared_with_id"}
    )
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(of = "id")
public class NoteShareEntity {

    @Id
    @UuidGenerator
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "note_id", nullable = false)
    private NoteEntity note;

    @Column(name = "shared_with_id", nullable = false)
    private UUID sharedWithId;

    @Column(name = "shared_with_username", nullable = false, length = 50)
    private String sharedWithUsername;

    @Column(name = "shared_by_id", nullable = false, updatable = false)
    private UUID sharedById;

    @CreationTimestamp
    @Column(name = "shared_at", updatable = false, nullable = false)
    private OffsetDateTime sharedAt;
}
