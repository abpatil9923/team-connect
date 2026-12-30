package com.cdac.teamconnect.presence;

import com.cdac.teamconnect.service.PresenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PresenceMessagingBridge {
    private final SimpMessagingTemplate messaging;

    @EventListener
    public void broadcastPresence(PresenceService.PresenceEvent event) {
        messaging.convertAndSend("/topic/presence", event);
    }

    @EventListener
    public void broadcastTyping(PresenceService.TypingEvent event) {
        messaging.convertAndSend("/topic/conversation/" + event.conversationId() + "/typing",
            new PresenceService.TypingNotice(event.employeeId()));
    }
}
