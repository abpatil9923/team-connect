package com.cdac.teamconnect.service;

import com.cdac.teamconnect.dto.ConversationDtos.*;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Service
public class ConversationService {
    private final JdbcTemplate jdbc;
    private final PresenceService presence;
    public ConversationService(JdbcTemplate jdbc, PresenceService presence) { this.jdbc = jdbc; this.presence = presence; }

    @Transactional
    public long openDirect(long me, long other) {
        if (me == other) throw new ResponseStatusException(BAD_REQUEST, "A direct conversation needs another employee");
        if (!Boolean.TRUE.equals(jdbc.queryForObject("select exists(select 1 from employees where employee_id=? and is_active)", Boolean.class, other)))
            throw new ResponseStatusException(NOT_FOUND, "Employee not found");
        long low = Math.min(me, other), high = Math.max(me, other);
        String key = low + ":" + high;
        jdbc.update("insert into conversations(conversation_type,direct_key,created_by) values('DIRECT',?,?) on conflict(direct_key) do nothing", key, me);
        long id = jdbc.queryForObject("select conversation_id from conversations where direct_key=?", Long.class, key);
        jdbc.update("insert into conversation_members(conversation_id,employee_id,member_role) values(?,?,'MEMBER') on conflict(conversation_id,employee_id) do update set is_active=true,left_at=null,deleted_at=null", id, me);
        jdbc.update("insert into conversation_members(conversation_id,employee_id,member_role) values(?,?,'MEMBER') on conflict(conversation_id,employee_id) do update set is_active=true,left_at=null,deleted_at=null", id, other);
        return id;
    }

    public List<ConversationView> list(long employeeId) {
        return list(employeeId, false);
    }

    public List<ConversationView> list(long employeeId, boolean savedOnly) {
        List<ConversationView> rows = jdbc.query("""
            select c.conversation_id, other.employee_id, other.first_name, other.last_name, other.profile_image_url, other.availability_status, other.availability_message, c.updated_at, cm.is_saved, cm.is_pinned,
                   lm.message_id, lm.sender_id, se.first_name || ' ' || se.last_name sender_name, lm.message_content, lm.message_type, lm.created_at,
                   (select count(*) from messages um where um.conversation_id=c.conversation_id and um.sender_id<>? and
                      (cm.last_read_message_id is null or um.message_id>cm.last_read_message_id)) unread_count
            from conversation_members cm join conversations c on c.conversation_id=cm.conversation_id
            join conversation_members om on om.conversation_id=c.conversation_id and om.employee_id<>cm.employee_id and om.is_active
            join employees other on other.employee_id=om.employee_id
            left join lateral (select * from messages m where m.conversation_id=c.conversation_id order by m.message_id desc limit 1) lm on true
            left join employees se on se.employee_id=lm.sender_id
            where cm.employee_id=? and cm.is_active and cm.deleted_at is null and c.is_active and c.conversation_type='DIRECT' and (not ? or cm.is_saved)
            order by cm.is_pinned desc, c.updated_at desc, c.conversation_id desc
            """, (rs, n) -> {
                MessageView last = rs.getObject("message_id") == null ? null : new MessageView(rs.getLong("message_id"), rs.getLong("conversation_id"),
                    rs.getLong("sender_id"), rs.getString("sender_name"), rs.getString("message_content"), rs.getString("message_type"), rs.getTimestamp("created_at").toInstant(), null, List.of(), false);
                return new ConversationView(rs.getLong("conversation_id"), rs.getLong("employee_id"), rs.getString("first_name"), rs.getString("last_name"),
                    rs.getString("profile_image_url"), rs.getTimestamp("updated_at").toInstant(), last, rs.getLong("unread_count"), false, rs.getBoolean("is_saved"), rs.getString("availability_status"), rs.getString("availability_message"), rs.getBoolean("is_pinned"));
            }, employeeId, employeeId, savedOnly);
        return rows.stream().map(row -> new ConversationView(row.conversationId(), row.employeeId(), row.firstName(), row.lastName(),
                row.profileImageUrl(), row.updatedAt(), row.lastMessage(), row.unreadCount(), presence.isOnline(row.employeeId()), row.saved(), row.availabilityStatus(), row.availabilityMessage(), row.pinned()))
                .toList();
    }

    public void setSaved(long conversationId, long employeeId, boolean saved) {
        requireMember(conversationId, employeeId);
        jdbc.update("update conversation_members set is_saved=? where conversation_id=? and employee_id=? and is_active", saved, conversationId, employeeId);
    }

    public void setPinned(long conversationId, long employeeId, boolean pinned) {
        requireMember(conversationId, employeeId);
        jdbc.update("update conversation_members set is_pinned=? where conversation_id=? and employee_id=? and is_active and deleted_at is null", pinned, conversationId, employeeId);
    }

    @Transactional
    public void deleteForEmployee(long conversationId, long employeeId) {
        requireMember(conversationId, employeeId);
        jdbc.update("update conversation_members set deleted_at=now(),is_saved=false,is_pinned=false where conversation_id=? and employee_id=? and is_active and deleted_at is null", conversationId, employeeId);
    }

    public void requireMember(long conversationId, long employeeId) {
        Boolean member = jdbc.queryForObject("select exists(select 1 from conversation_members where conversation_id=? and employee_id=? and is_active and deleted_at is null)", Boolean.class, conversationId, employeeId);
        if (!Boolean.TRUE.equals(member)) throw new ResponseStatusException(FORBIDDEN, "Conversation membership required");
    }

}
