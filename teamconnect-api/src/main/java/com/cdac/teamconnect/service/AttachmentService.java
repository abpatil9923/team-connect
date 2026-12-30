package com.cdac.teamconnect.service;

import com.cdac.teamconnect.attachment.AttachmentStorage;
import com.cdac.teamconnect.dto.ConversationDtos.AttachmentView;

import java.io.IOException;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Service
@RequiredArgsConstructor
public class AttachmentService {
    private final JdbcTemplate jdbc;
    private final ConversationService conversations;
    private final AttachmentStorage storage;
    @Value("${app.attachments.max-size-bytes:10485760}") private long maxSize;
    @Value("${app.attachments.allowed-content-types:image/jpeg,image/png,image/gif,image/webp,application/pdf,text/plain}") private String allowedTypes;

    @Transactional
    public AttachmentView upload(long employeeId, long conversationId, MultipartFile file) {
        conversations.requireMember(conversationId, employeeId);
        if (file == null || file.isEmpty()) throw new ResponseStatusException(BAD_REQUEST, "Choose a non-empty file");
        if (file.getSize() > maxSize) throw new ResponseStatusException(PAYLOAD_TOO_LARGE, "File exceeds the upload size limit");
        String type = file.getContentType() == null ? "application/octet-stream" : file.getContentType().toLowerCase(Locale.ROOT);
        Set<String> allowed = Set.of(allowedTypes.toLowerCase(Locale.ROOT).split("\\s*,\\s*"));
        if (!allowed.contains(type)) throw new ResponseStatusException(UNSUPPORTED_MEDIA_TYPE, "This file type is not allowed");
        String original = file.getOriginalFilename() == null ? "attachment" : file.getOriginalFilename().replace('\\', '/');
        original = original.substring(original.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}]", "_");
        if (original.isBlank()) original = "attachment";
        if (original.length() > 255) original = original.substring(original.length() - 255);
        String key = UUID.randomUUID().toString();
        try (var input = file.getInputStream()) { storage.store(key, input); }
        catch (IOException ex) { storage.delete(key); throw new ResponseStatusException(INTERNAL_SERVER_ERROR, "Could not store attachment"); }
        try {
            Long id = jdbc.queryForObject("insert into conversation_attachments(conversation_id,uploaded_by,storage_key,original_filename,content_type,file_size) values(?,?,?,?,?,?) returning attachment_id", Long.class, conversationId, employeeId, key, original, type, file.getSize());
            return new AttachmentView(id, original, type, file.getSize());
        } catch (RuntimeException ex) { storage.delete(key); throw ex; }
    }

    public Download download(long employeeId, long attachmentId) {
        Download download = jdbc.query("select conversation_id,storage_key,original_filename,content_type,file_size from conversation_attachments where attachment_id=?", rs -> rs.next() ? new Download(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getLong(5), null) : null, attachmentId);
        if (download == null) throw new ResponseStatusException(NOT_FOUND, "Attachment not found");
        conversations.requireMember(download.conversationId(), employeeId);
        return new Download(download.conversationId(), download.storageKey(), download.filename(), download.contentType(), download.size(), storage.load(download.storageKey()));
    }
    public record Download(long conversationId, String storageKey, String filename, String contentType, long size, Resource resource) {}
}
