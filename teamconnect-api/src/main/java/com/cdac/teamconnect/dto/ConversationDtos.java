package com.cdac.teamconnect.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class ConversationDtos {
    private ConversationDtos() {}
    public record OpenDirectRequest(@NotNull Long employeeId) {}
    public record ConversationView(long conversationId, long employeeId, String firstName, String lastName,
                                   String profileImageUrl, Instant updatedAt, MessageView lastMessage,
                                   long unreadCount, boolean online, boolean saved, String availabilityStatus, String availabilityMessage, boolean pinned) {}
    public record AttachmentView(long attachmentId, String originalFilename, String contentType, long size) {}
    public record MessageView(long messageId, long conversationId, long senderId, String senderName,
                              String content, String messageType, Instant createdAt, String clientId,
                              List<AttachmentView> attachments, boolean deleted) {}
    public record Page(List<MessageView> items, Long nextBefore) {}
    public record SendMessageRequest(@NotNull Long conversationId, String content, String clientId,
                                     List<Long> attachmentIds) {}
    public record SavedConversationRequest(@NotNull Boolean saved) {}
    public record ReadRequest(@NotNull Long messageId) {}
    public record WsSend(long conversationId, String content, String clientId, List<Long> attachmentIds) {}
    public record WsEvent(String type, MessageView message) {}
    public record TypingEvent(long employeeId) {}
    public record WsTyping(long conversationId) {}
    public record AvailabilityRequest(@NotNull String status, String message) {}
    public record AvailabilityView(String status, boolean online) {}
    public record PinView(long conversationId, long messageId, long pinnedBy, Instant pinnedAt, MessageView message) {}
    public record PinEvent(long conversationId, long messageId, long pinnedBy, boolean pinned, Instant pinnedAt) {}
    public record DeleteMessagesRequest(@NotEmpty @Size(max = 100) List<@NotNull Long> messageIds) {}
}
