package com.cdac.teamconnect.presence;

import com.cdac.teamconnect.service.PresenceService;
import java.security.Principal;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

@Component
@RequiredArgsConstructor
@Slf4j
public class PresenceLifecycle {
    private final PresenceService presence;
    private final ConcurrentHashMap<Long, Set<String>> sessions = new ConcurrentHashMap<>();

    @EventListener
    public synchronized void connected(SessionConnectedEvent event) {
        log.info("WS connected, user = {}", event.getUser() == null ? null : event.getUser().getName());
        Principal user = event.getUser();
        if (user == null) return;
        long employeeId = Long.parseLong(user.getName());
        String sessionId = StompHeaderAccessor.wrap(event.getMessage()).getSessionId();
        Set<String> ids = sessions.computeIfAbsent(employeeId, ignored -> new HashSet<>());
        if (ids.add(sessionId) && ids.size() == 1) presence.online(employeeId);
    }

    @EventListener
    public synchronized void disconnected(SessionDisconnectEvent event) {
        Principal user = event.getUser();
        if (user == null) return;
        long employeeId = Long.parseLong(user.getName());
        Set<String> ids = sessions.get(employeeId);
        if (ids != null && ids.remove(event.getSessionId()) && ids.isEmpty()) {
            sessions.remove(employeeId);
            presence.offline(employeeId);
        }
    }

    @Scheduled(fixedDelay = 30000)
    public synchronized void refreshActivePresenceTtls() {
        sessions.keySet().forEach(presence::refreshOnlineTtl);
    }
}