CREATE TABLE conversations (
    conversation_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    conversation_type VARCHAR(20) NOT NULL CHECK (conversation_type IN ('DIRECT', 'GROUP', 'CHANNEL')),
    conversation_name VARCHAR(150),
    profile_image_url TEXT,
    direct_key VARCHAR(50) UNIQUE,
    created_by BIGINT NOT NULL REFERENCES employees(employee_id),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK ((conversation_type = 'DIRECT') = (direct_key IS NOT NULL))
);

CREATE TABLE messages (
    message_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    conversation_id BIGINT NOT NULL REFERENCES conversations(conversation_id),
    sender_id BIGINT NOT NULL REFERENCES employees(employee_id),
    parent_message_id BIGINT REFERENCES messages(message_id),
    message_type VARCHAR(20) NOT NULL DEFAULT 'TEXT' CHECK (message_type IN ('TEXT', 'SYSTEM')),
    message_content TEXT NOT NULL CHECK (char_length(message_content) BETWEEN 1 AND 4000),
    is_edited BOOLEAN NOT NULL DEFAULT FALSE,
    edited_at TIMESTAMPTZ,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_messages_conversation_cursor ON messages(conversation_id, created_at DESC, message_id DESC);
CREATE INDEX idx_messages_sender ON messages(sender_id);

CREATE TABLE conversation_members (
    member_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    conversation_id BIGINT NOT NULL REFERENCES conversations(conversation_id),
    employee_id BIGINT NOT NULL REFERENCES employees(employee_id),
    member_role VARCHAR(30) NOT NULL DEFAULT 'MEMBER' CHECK (member_role IN ('ADMIN', 'MEMBER')),
    last_read_message_id BIGINT REFERENCES messages(message_id),
    joined_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    left_at TIMESTAMPTZ,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE(conversation_id, employee_id)
);
CREATE INDEX idx_conversation_members_employee ON conversation_members(employee_id, conversation_id);

CREATE OR REPLACE FUNCTION touch_conversation_updated_at() RETURNS TRIGGER AS $$
BEGIN
    UPDATE conversations SET updated_at = NEW.created_at WHERE conversation_id = NEW.conversation_id;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;
CREATE TRIGGER trg_message_touches_conversation AFTER INSERT ON messages
    FOR EACH ROW EXECUTE FUNCTION touch_conversation_updated_at();
