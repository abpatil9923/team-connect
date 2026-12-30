package com.cdac.teamconnect.message;

import com.cdac.teamconnect.dto.ConversationDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class MessageController {
    private final MessageService messages;
    private final SimpMessagingTemplate messaging;

    @PostMapping("/api/messages")
    public MessageView send(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SendMessageRequest body) {
        MessageView saved = messages.send(Long.parseLong(jwt.getSubject()), body.conversationId(), body.content(), body.clientId(), body.attachmentIds());
        messaging.convertAndSend("/topic/conversation/" + body.conversationId(), new WsEvent("MESSAGE", saved));
        return saved;
    }
    @GetMapping("/api/messages/{id}")
    public MessageView get(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return messages.get(Long.parseLong(jwt.getSubject()), id);
    }
    @DeleteMapping("/api/conversations/{conversationId}/messages")
    public List<MessageView> deleteSelected(@AuthenticationPrincipal Jwt jwt, @PathVariable long conversationId,
                                             @Valid @RequestBody DeleteMessagesRequest body) {
        long employeeId = Long.parseLong(jwt.getSubject());
        List<MessageView> deleted = messages.deleteSelected(employeeId, conversationId, body.messageIds());
        for (MessageView message : deleted) {
            messaging.convertAndSend("/topic/conversation/" + conversationId, new WsEvent("MESSAGE_DELETED", message));
            messaging.convertAndSend("/topic/conversation/" + conversationId + "/pins",
                new PinEvent(conversationId, message.messageId(), employeeId, false, null));
        }
        return deleted;
    }
    @PostMapping("/api/messages/{id}/read")
    public void read(@AuthenticationPrincipal Jwt jwt, @PathVariable long id, @RequestBody(required = false) ReadRequest body) {
        if (body != null && id != body.messageId()) throw new ResponseStatusException(BAD_REQUEST, "Path and body message ids differ");
        messages.markRead(Long.parseLong(jwt.getSubject()), id);
    }
}
