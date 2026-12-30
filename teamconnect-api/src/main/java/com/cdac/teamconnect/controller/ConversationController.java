package com.cdac.teamconnect.controller;

import com.cdac.teamconnect.dto.ConversationDtos.*;
import com.cdac.teamconnect.service.ConversationService;
import com.cdac.teamconnect.message.MessageService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class ConversationController {
    private final ConversationService service;
    private final MessageService messages;
    private long me(Jwt jwt) { return Long.parseLong(jwt.getSubject()); }

    @PostMapping("/api/conversations/direct")
    public ConversationView open(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody OpenDirectRequest body) {
        long id = service.openDirect(me(jwt), body.employeeId());
        return service.list(me(jwt)).stream().filter(c -> c.conversationId() == id).findFirst().orElseThrow();
    }
    @GetMapping("/api/conversations")
    public List<ConversationView> list(@AuthenticationPrincipal Jwt jwt, @RequestParam(defaultValue = "false") boolean savedOnly) { return service.list(me(jwt), savedOnly); }
    @GetMapping("/api/conversations/{id}")
    public ConversationView get(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        service.requireMember(id, me(jwt));
        return service.list(me(jwt)).stream().filter(c -> c.conversationId() == id).findFirst().orElseThrow();
    }
    @PutMapping("/api/conversations/{id}/saved")
    public void save(@AuthenticationPrincipal Jwt jwt, @PathVariable long id, @Valid @RequestBody SavedConversationRequest body) {
        service.setSaved(id, me(jwt), body.saved());
    }
    @PutMapping("/api/conversations/{id}/pinned")
    public void pinConversation(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        service.setPinned(id, me(jwt), true);
    }
    @DeleteMapping("/api/conversations/{id}/pinned")
    public void unpinConversation(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        service.setPinned(id, me(jwt), false);
    }
    @DeleteMapping("/api/conversations/{id}")
    public void deleteConversation(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        service.deleteForEmployee(id, me(jwt));
    }
    @GetMapping("/api/conversations/{id}/messages")
    public Page history(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
                        @RequestParam(required = false) Long before, @RequestParam(defaultValue = "50") int limit) {
        return messages.history(me(jwt), id, before, limit);
    }
}
