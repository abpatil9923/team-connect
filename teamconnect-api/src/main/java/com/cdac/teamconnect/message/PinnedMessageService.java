package com.cdac.teamconnect.message;

import com.cdac.teamconnect.dto.ConversationDtos.MessageView;
import com.cdac.teamconnect.dto.ConversationDtos.PinView;
import com.cdac.teamconnect.service.ConversationService;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class PinnedMessageService {
    private final JdbcTemplate jdbc;
    private final ConversationService conversations;
    private final MessageService messages;

    public List<PinView> list(long employeeId, long conversationId) {
        conversations.requireMember(conversationId, employeeId);
        return jdbc.query("""
            select conversation_id, message_id, pinned_by, pinned_at
            from conversation_pinned_messages where conversation_id=? order by pinned_at desc, message_id desc
            """, (rs, row) -> new PinView(rs.getLong("conversation_id"), rs.getLong("message_id"),
            rs.getLong("pinned_by"), rs.getTimestamp("pinned_at").toInstant(), messages.get(employeeId, rs.getLong("message_id"))), conversationId);
    }

    @Transactional
    public PinView pin(long employeeId, long conversationId, long messageId) {
        conversations.requireMember(conversationId, employeeId);
        Long messageConversation = jdbc.query("select conversation_id from messages where message_id=?",
            rs -> rs.next() ? rs.getLong(1) : null, messageId);
        if (messageConversation == null) throw new ResponseStatusException(NOT_FOUND, "Message not found");
        if (messageConversation != conversationId) throw new ResponseStatusException(NOT_FOUND, "Message is not in this conversation");
        jdbc.update("insert into conversation_pinned_messages(conversation_id,message_id,pinned_by) values(?,?,?) on conflict(conversation_id,message_id) do nothing",
            conversationId, messageId, employeeId);
        return find(employeeId, conversationId, messageId);
    }

    @Transactional
    public void unpin(long employeeId, long conversationId, long messageId) {
        conversations.requireMember(conversationId, employeeId);
        jdbc.update("delete from conversation_pinned_messages where conversation_id=? and message_id=?", conversationId, messageId);
    }

    private PinView find(long employeeId, long conversationId, long messageId) {
        return jdbc.query("select conversation_id,message_id,pinned_by,pinned_at from conversation_pinned_messages where conversation_id=? and message_id=?",
            rs -> rs.next() ? new PinView(rs.getLong("conversation_id"), rs.getLong("message_id"), rs.getLong("pinned_by"),
                rs.getTimestamp("pinned_at").toInstant(), messages.get(employeeId, messageId)) : null, conversationId, messageId);
    }
}
