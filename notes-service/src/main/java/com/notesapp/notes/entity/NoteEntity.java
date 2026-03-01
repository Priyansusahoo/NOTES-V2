package com.notesapp.notes.entity;

import com.notesapp.notes.enums.NoteStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Represents a note owned by a user.
 *
 * Design decisions:
 * - owner_id / owner_username: owner_id is the authoritative identifier (UUID from auth-service).
 *   owner_username is denormalized for display efficiency (avoids cross-service calls on read).
 * - is_shared: public flag — any authenticated user can read the note if true.
 * - NoteShares: explicit share records for per-user viewer access tracking.
 * - Soft delete via NoteStatus.DELETED — never hard-delete user data.
 */
@Entity
@Table(
    name = "notes",
    indexes = {
        @Index(name = "idx_notes_owner_id",       columnList = "owner_id"),
        @Index(name = "idx_notes_owner_username", columnList = "owner_username"),
        @Index(name = "idx_notes_status",         columnList = "status")
    }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = "shares")
@EqualsAndHashCode(of = "id")
public class NoteEntity {

    @Id
    @UuidGenerator
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private UUID ownerId;

    @Column(name = "owner_username", nullable = false, updatable = false, length = 50)
    private String ownerUsername;

    @Column(name = "is_shared", nullable = false)
    @Builder.Default
    private boolean shared = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private NoteStatus status = NoteStatus.ACTIVE;

    @OneToMany(mappedBy = "note", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private Set<NoteShareEntity> shares = new HashSet<>();

    @CreationTimestamp
    @Column(name = "created_at", updatable = false, nullable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    /** Soft delete — never actually removes the row. */
    public void softDelete() {
        this.status = NoteStatus.DELETED;
    }

    public boolean isOwnedBy(UUID userId) {
        return this.ownerId.equals(userId);
    }

    public boolean isAccessibleBy(UUID userId) {
        return isOwnedBy(userId)
                || this.shared
                || this.shares.stream().anyMatch(s -> s.getSharedWithId().equals(userId));
    }
}
