package com.cdac.teamconnect.controller;

import com.cdac.teamconnect.service.AttachmentService;
import com.cdac.teamconnect.dto.ConversationDtos.AttachmentView;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequiredArgsConstructor
public class AttachmentController {
    private final AttachmentService attachments;
    @PostMapping(value="/api/conversations/{id}/attachments", consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public AttachmentView upload(@AuthenticationPrincipal Jwt jwt, @PathVariable long id, @RequestPart("file") MultipartFile file) {
        return attachments.upload(Long.parseLong(jwt.getSubject()), id, file);
    }
    @GetMapping("/api/attachments/{id}")
    public ResponseEntity<Resource> download(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        AttachmentService.Download file = attachments.download(Long.parseLong(jwt.getSubject()), id);
        String disposition = file.contentType().startsWith("image/") || file.contentType().equals("application/pdf") ? "inline" : "attachment";
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(file.contentType())).contentLength(file.size())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.builder(disposition).filename(file.filename()).build().toString()).body(file.resource());
    }
}
