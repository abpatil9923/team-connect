ALTER TABLE conversation_members
    ADD COLUMN is_pinned BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN deleted_at TIMESTAMPTZ;

CREATE INDEX idx_conversation_members_visible_list
    ON conversation_members(employee_id, is_pinned DESC, conversation_id)
    WHERE is_active AND deleted_at IS NULL;
