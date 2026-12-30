ALTER TABLE employees
    ADD COLUMN availability_status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE'
    CHECK (availability_status IN ('AVAILABLE', 'AWAY', 'APPEAR_AWAY', 'OFFLINE', 'OUT_OF_OFFICE'));

CREATE TABLE conversation_pinned_messages (
    conversation_id BIGINT NOT NULL REFERENCES conversations(conversation_id) ON DELETE CASCADE,
    message_id BIGINT NOT NULL REFERENCES messages(message_id) ON DELETE CASCADE,
    pinned_by BIGINT NOT NULL REFERENCES employees(employee_id),
    pinned_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (conversation_id, message_id)
);
CREATE INDEX idx_pinned_messages_conversation ON conversation_pinned_messages(conversation_id, pinned_at DESC);
