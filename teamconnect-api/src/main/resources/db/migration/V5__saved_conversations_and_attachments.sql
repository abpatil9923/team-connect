ALTER TABLE conversation_members
    ADD COLUMN is_saved BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE messages
    ALTER COLUMN message_content DROP NOT NULL;

CREATE TABLE conversation_attachments (
    attachment_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    conversation_id BIGINT NOT NULL REFERENCES conversations(conversation_id),
    uploaded_by BIGINT NOT NULL REFERENCES employees(employee_id),
    message_id BIGINT REFERENCES messages(message_id),
    storage_key VARCHAR(100) NOT NULL UNIQUE,
    original_filename VARCHAR(255) NOT NULL,
    content_type VARCHAR(128) NOT NULL,
    file_size BIGINT NOT NULL CHECK (file_size > 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_conversation_attachments_message
    ON conversation_attachments(message_id, attachment_id);
CREATE INDEX idx_conversation_attachments_owner
    ON conversation_attachments(conversation_id, uploaded_by);
