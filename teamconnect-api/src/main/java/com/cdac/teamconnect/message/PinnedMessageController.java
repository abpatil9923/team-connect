package com.cdac.teamconnect.message;

import com.cdac.teamconnect.dto.ConversationDtos.PinEvent;
import com.cdac.teamconnect.dto.ConversationDtos.PinView;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class PinnedMessageController {
    private final PinnedMessageService pins;
    private final SimpMessagingTemplate messaging;

    @GetMapping("/api/conversations/{conversationId}/pinned-messages")
    public List<PinView> list(@AuthenticationPrincipal Jwt jwt, @PathVariable long conversationId) {
        return pins.list(Long.parseLong(jwt.getSubject()), conversationId);
    }

    @PutMapping("/api/conversations/{conversationId}/messages/{messageId}/pin")
    public PinView pin(@AuthenticationPrincipal Jwt jwt, @PathVariable long conversationId, @PathVariable long messageId) {
        long employeeId = Long.parseLong(jwt.getSubject());
        PinView result = pins.pin(employeeId, conversationId, messageId);
        messaging.convertAndSend("/topic/conversation/" + conversationId + "/pins",
            new PinEvent(conversationId, messageId, result.pinnedBy(), true, result.pinnedAt()));
        return result;
    }

    @DeleteMapping("/api/conversations/{conversationId}/messages/{messageId}/pin")
    public void unpin(@AuthenticationPrincipal Jwt jwt, @PathVariable long conversationId, @PathVariable long messageId) {
        long employeeId = Long.parseLong(jwt.getSubject());
        pins.unpin(employeeId, conversationId, messageId);
        messaging.convertAndSend("/topic/conversation/" + conversationId + "/pins",
            new PinEvent(conversationId, messageId, employeeId, false, null));
    }
}
