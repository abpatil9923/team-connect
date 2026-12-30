package com.cdac.teamconnect.presence;

import com.cdac.teamconnect.dto.ConversationDtos.AvailabilityRequest;
import com.cdac.teamconnect.dto.ConversationDtos.AvailabilityView;
import com.cdac.teamconnect.service.PresenceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/presence/me")
@RequiredArgsConstructor
public class PresenceController {
    private final PresenceService presence;

    @GetMapping
    public AvailabilityView get(@AuthenticationPrincipal Jwt jwt) {
        long employeeId = Long.parseLong(jwt.getSubject());
        return new AvailabilityView(presence.getStatus(employeeId), presence.isOnline(employeeId));
    }

    @PutMapping
    public AvailabilityView update(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AvailabilityRequest request) {
        long employeeId = Long.parseLong(jwt.getSubject());
        String status = presence.setStatus(employeeId, request.status(), request.message());
        return new AvailabilityView(status, presence.isOnline(employeeId));
    }
}
