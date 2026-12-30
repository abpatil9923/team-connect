package com.cdac.teamconnect.service;

import java.time.Duration;
import java.util.Locale;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
@Slf4j
public class PresenceService {
    private static final Duration PRESENCE_TTL = Duration.ofSeconds(90);
    private final StringRedisTemplate redis;
    private final ApplicationEventPublisher events;
    private final JdbcTemplate jdbc;
    public PresenceService(StringRedisTemplate redis, ApplicationEventPublisher events, JdbcTemplate jdbc) { this.redis = redis; this.events = events; this.jdbc = jdbc; }

    public void online(long employeeId) {
        try {
            redis.opsForValue().set("presence:" + employeeId, "ONLINE", PRESENCE_TTL);
            log.info("presence SET for {}", employeeId);
        } catch (RuntimeException e) {
            log.error("Redis SET failed for {}", employeeId, e);
        }
        publish(employeeId);
    }
    public void offline(long employeeId) {
        try { redis.delete("presence:" + employeeId); } catch (RuntimeException ignored) { }
        jdbc.update("update employees set last_seen_at=now() where employee_id=? and is_active", employeeId);
        publish(employeeId);
    }
    public void typing(long conversationId, long employeeId) {
        try { redis.opsForValue().set("typing:" + conversationId + ":" + employeeId, "1", Duration.ofSeconds(5)); } catch (RuntimeException ignored) { }
        events.publishEvent(new TypingEvent(conversationId, employeeId));
    }
    public void refreshOnlineTtl(long employeeId) {
        try {
            redis.opsForValue().set("presence:" + employeeId, "ONLINE", PRESENCE_TTL);
        } catch (RuntimeException e) {
            log.warn("Redis refresh failed for {}", employeeId, e);
        }
    }
    public boolean isOnline(long employeeId) {
        try {
            var online = Boolean.TRUE.equals(redis.hasKey("presence:" + employeeId));
            log.info("presence CHECK for {}", employeeId);
            return online;
        } catch (RuntimeException e) {
            log.error("Redis check failed for {}", employeeId, e);
            return false;
        }
    }
    public String getStatus(long employeeId) {
        return jdbc.query("select availability_status from employees where employee_id=? and is_active", rs -> {
            if (!rs.next()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee not found");
            return rs.getString(1);
        }, employeeId);
    }
    public String setStatus(long employeeId, String requestedStatus, String message) {
        String status = requestedStatus == null ? "" : requestedStatus.trim().replace('-', '_').toUpperCase(Locale.ROOT);
        if (!status.matches("AVAILABLE|AWAY|APPEAR_AWAY|OFFLINE|OUT_OF_OFFICE"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status must be AVAILABLE, AWAY, APPEAR_AWAY, OFFLINE, or OUT_OF_OFFICE");
        int updated = jdbc.update("update employees set availability_status=?, availability_message=? where employee_id=? and is_active", status, message, employeeId);
        if (updated == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee not found");
        publish(employeeId);
        return status;
    }
    private void publish(long employeeId) {
        events.publishEvent(new PresenceEvent(employeeId, isOnline(employeeId), getStatus(employeeId)));
    }
    public record PresenceEvent(long employeeId, boolean online, String availabilityStatus) {}
    public record TypingEvent(long conversationId, long employeeId) {}
    public record TypingNotice(long employeeId) {}
}
