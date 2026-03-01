-- ─────────────────────────────────────────────────────────────────────────────
-- Notes Service Schema
-- ─────────────────────────────────────────────────────────────────────────────

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- ─── Notes ───────────────────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS notes (
    id              UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    title           VARCHAR(255) NOT NULL,
    content         TEXT         NOT NULL,
    owner_id        UUID         NOT NULL,   -- References users.id in auth-service (logical FK)
    owner_username  VARCHAR(50)  NOT NULL,   -- Denormalized for read performance
    is_shared       BOOLEAN      NOT NULL DEFAULT FALSE,
    status          VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_notes_status CHECK (status IN ('ACTIVE', 'ARCHIVED', 'DELETED')),
    CONSTRAINT chk_title_length  CHECK (char_length(title) >= 1)
);

-- ─── Note Shares ─────────────────────────────────────────────────────────────
-- Records which users have viewer access to which notes.
-- When a note is shared with a user, a row is added here.
CREATE TABLE IF NOT EXISTS note_shares (
    id              UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    note_id         UUID         NOT NULL REFERENCES notes(id) ON DELETE CASCADE,
    shared_with_id  UUID         NOT NULL,   -- The viewer's user ID from auth-service
    shared_with_username VARCHAR(50) NOT NULL,
    shared_by_id    UUID         NOT NULL,   -- The owner who shared it
    shared_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT uq_note_share UNIQUE (note_id, shared_with_id)
);

-- ─── Indexes ─────────────────────────────────────────────────────────────────
CREATE INDEX IF NOT EXISTS idx_notes_owner_id       ON notes(owner_id);
CREATE INDEX IF NOT EXISTS idx_notes_owner_username ON notes(owner_username);
CREATE INDEX IF NOT EXISTS idx_notes_is_shared      ON notes(is_shared) WHERE is_shared = TRUE;
CREATE INDEX IF NOT EXISTS idx_notes_status         ON notes(status);
CREATE INDEX IF NOT EXISTS idx_shares_note_id       ON note_shares(note_id);
CREATE INDEX IF NOT EXISTS idx_shares_shared_with   ON note_shares(shared_with_id);

-- ─── Updated-at trigger ───────────────────────────────────────────────────────
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_notes_updated_at ON notes;
CREATE TRIGGER trg_notes_updated_at
    BEFORE UPDATE ON notes
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();
