package com.cdac.teamconnect.message;

import com.cdac.teamconnect.dto.ConversationDtos.*;
import com.cdac.teamconnect.service.ConversationService;
import com.cdac.teamconnect.service.PresenceService;
import java.security.Principal;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

@Controller
@RequiredArgsConstructor
public class MessageWebSocketController {
    private final ConversationService conversations;
    private final MessageService messages;
    private final PresenceService presence;
    private final SimpMessagingTemplate messaging;

    @MessageMapping("message.send")
    public void send(@Payload WsSend request, Principal principal) {
        long employee = Long.parseLong(principal.getName());
        MessageView saved = messages.send(employee, request.conversationId(), request.content(), request.clientId(), request.attachmentIds());
        messaging.convertAndSend("/topic/conversation/" + request.conversationId(), new WsEvent("MESSAGE", saved));
    }

    @MessageMapping("message.typing")
    public void typing(@Payload WsTyping request, Principal principal) {
        long employee = Long.parseLong(principal.getName());
        conversations.requireMember(request.conversationId(), employee);
        presence.typing(request.conversationId(), employee);
    }
}
