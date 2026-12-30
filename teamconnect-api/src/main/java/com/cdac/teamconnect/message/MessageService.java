package com.cdac.teamconnect.message;

import com.cdac.teamconnect.dto.ConversationDtos.*;
import com.cdac.teamconnect.service.ConversationService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Service
@RequiredArgsConstructor
public class MessageService {
    private final JdbcTemplate jdbc;
    private final ConversationService conversations;

    @Transactional
    public MessageView send(long sender, long conversationId, String content, String clientId) {
        return send(sender, conversationId, content, clientId, List.of());
    }

    @Transactional
    public MessageView send(long sender, long conversationId, String content, String clientId, List<Long> attachmentIds) {
        conversations.requireMember(conversationId, sender);
        String text = content == null ? "" : content.trim();
        List<Long> ids = attachmentIds == null ? List.of() : attachmentIds.stream().distinct().toList();
        if (text.isEmpty() && ids.isEmpty()) throw new ResponseStatusException(BAD_REQUEST, "Message or attachment is required");
        if (text.length() > 4000) throw new ResponseStatusException(BAD_REQUEST, "Message cannot exceed 4000 characters");
        if (ids.size() > 10) throw new ResponseStatusException(BAD_REQUEST, "A message can contain up to 10 attachments");
        if (clientId == null || clientId.isBlank() || clientId.length() > 100) throw new ResponseStatusException(BAD_REQUEST, "A valid clientId is required");
        Long existing = jdbc.query("select message_id, conversation_id from messages where sender_id=? and client_id=?", rs -> rs.next() ? (rs.getLong("conversation_id") == conversationId ? rs.getLong("message_id") : -1L) : null, sender, clientId);
        if (existing != null) {
            if (existing < 0) throw new ResponseStatusException(CONFLICT, "clientId was already used for another conversation");
            return get(sender, existing);
        }
        for (Long id : ids) {
            Integer count = jdbc.queryForObject("select count(*) from conversation_attachments where attachment_id=? and conversation_id=? and uploaded_by=? and message_id is null", Integer.class, id, conversationId, sender);
            if (count == null || count != 1) throw new ResponseStatusException(BAD_REQUEST, "Attachment is unavailable for this message");
        }
        Long messageId = jdbc.queryForObject("insert into messages(conversation_id,sender_id,message_content,client_id) values(?,?,?,?) returning message_id", Long.class, conversationId, sender, text.isEmpty() ? null : text, clientId);
        for (Long id : ids) jdbc.update("update conversation_attachments set message_id=? where attachment_id=? and message_id is null", messageId, id);
        return get(sender, messageId);
    }

    public MessageView get(long employeeId, long messageId) {
        MessageView result = jdbc.query("select m.message_id,m.conversation_id,m.sender_id,e.first_name || ' ' || e.last_name sender_name,m.message_content,m.message_type,m.created_at,m.client_id,m.is_deleted from messages m join employees e on e.employee_id=m.sender_id where m.message_id=?", rs -> {
            if (!rs.next()) return null;
            long convo = rs.getLong("conversation_id");
            conversations.requireMember(convo, employeeId);
            boolean deleted = rs.getBoolean("is_deleted");
            return new MessageView(rs.getLong("message_id"), convo, rs.getLong("sender_id"), rs.getString("sender_name"), deleted ? "Message deleted" : rs.getString("message_content"), rs.getString("message_type"), rs.getTimestamp("created_at").toInstant(), rs.getString("client_id"), deleted ? List.of() : attachments(rs.getLong("message_id")), deleted);
        }, messageId);
        if (result == null) throw new ResponseStatusException(NOT_FOUND, "Message not found");
        return result;
    }

    public Page history(long employeeId, long conversationId, Long before, int limit) {
        conversations.requireMember(conversationId, employeeId);
        int size = Math.max(1, Math.min(limit, 100));
        String baseQuery = "select m.message_id,m.conversation_id,m.sender_id,e.first_name || ' ' || e.last_name sender_name,m.message_content,m.message_type,m.created_at,m.client_id,m.is_deleted "
            + "from messages m join employees e on e.employee_id=m.sender_id where m.conversation_id=? ";
        String sql = before == null
            ? baseQuery + "order by m.message_id desc limit ?"
            : baseQuery + "and m.message_id < ? order by m.message_id desc limit ?";
        List<MessageView> rows = before == null
            ? jdbc.query(sql, this::mapMessage, conversationId, size + 1)
            : jdbc.query(sql, this::mapMessage, conversationId, before, size + 1);
        boolean more = rows.size() > size;
        if (more) rows = rows.subList(0, size);
        Long next = more && !rows.isEmpty() ? rows.get(rows.size() - 1).messageId() : null;
        return new Page(rows, next);
    }

    private MessageView mapMessage(java.sql.ResultSet rs, int row) throws java.sql.SQLException {
        long messageId = rs.getLong("message_id");
        boolean deleted = rs.getBoolean("is_deleted");
        return new MessageView(messageId, rs.getLong("conversation_id"), rs.getLong("sender_id"),
            rs.getString("sender_name"), deleted ? "Message deleted" : rs.getString("message_content"), rs.getString("message_type"),
            rs.getTimestamp("created_at").toInstant(), rs.getString("client_id"), deleted ? List.of() : attachments(messageId), deleted);
    }

    @Transactional
    public List<MessageView> deleteSelected(long employeeId, long conversationId, List<Long> requestedIds) {
        conversations.requireMember(conversationId, employeeId);
        List<Long> ids = requestedIds == null ? List.of() : requestedIds.stream().distinct().toList();
        if (ids.isEmpty() || ids.size() > 100) throw new ResponseStatusException(BAD_REQUEST, "Select between 1 and 100 messages");
        for (Long id : ids) {
            MessageOwner owner = jdbc.query("select conversation_id,sender_id from messages where message_id=?",
                rs -> rs.next() ? new MessageOwner(rs.getLong(1), rs.getLong(2)) : null, id);
            if (owner == null) throw new ResponseStatusException(NOT_FOUND, "Message not found: " + id);
            if (owner.conversationId() != conversationId) throw new ResponseStatusException(BAD_REQUEST, "All selected messages must be in this conversation");
            if (owner.senderId() != employeeId) throw new ResponseStatusException(FORBIDDEN, "You can delete only messages you sent");
        }
        for (Long id : ids) {
            jdbc.update("update messages set is_deleted=true,deleted_at=now(),message_content=null,updated_at=now() where message_id=? and sender_id=? and not is_deleted", id, employeeId);
            jdbc.update("delete from conversation_pinned_messages where conversation_id=? and message_id=?", conversationId, id);
        }
        return ids.stream().map(id -> get(employeeId, id)).toList();
    }

    private record MessageOwner(long conversationId, long senderId) {}

    private List<AttachmentView> attachments(long messageId) {
        return jdbc.query("select attachment_id,original_filename,content_type,file_size from conversation_attachments where message_id=? order by attachment_id", (rs, n) -> new AttachmentView(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getLong(4)), messageId);
    }

    @Transactional
    public void markRead(long employeeId, long messageId) {
        Long conversationId = jdbc.query("select conversation_id from messages where message_id=?", rs -> rs.next() ? rs.getLong(1) : null, messageId);
        if (conversationId == null) throw new ResponseStatusException(NOT_FOUND, "Message not found");
        conversations.requireMember(conversationId, employeeId);
        jdbc.update("update conversation_members set last_read_message_id=greatest(coalesce(last_read_message_id,0),?) where conversation_id=? and employee_id=? and is_active", messageId, conversationId, employeeId);
    }
}
