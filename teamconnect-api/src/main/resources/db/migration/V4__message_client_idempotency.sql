ALTER TABLE messages ADD COLUMN client_id VARCHAR(100);

CREATE UNIQUE INDEX uq_messages_sender_client_id
    ON messages(sender_id, client_id)
    WHERE client_id IS NOT NULL;
