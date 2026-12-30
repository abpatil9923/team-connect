package com.cdac.teamconnect.attachment;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.attachments.storage-provider", havingValue = "local", matchIfMissing = true)
public class LocalAttachmentStorage implements AttachmentStorage {
    private final Path root;
    public LocalAttachmentStorage(@Value("${app.attachments.storage-dir:./data/attachments}") String directory) {
        this.root = Path.of(directory).toAbsolutePath().normalize();
    }
    private Path resolve(String key) {
        if (key == null || !key.matches("[a-f0-9-]{36}")) throw new IllegalArgumentException("Invalid storage key");
        Path path = root.resolve(key).normalize();
        if (!path.startsWith(root)) throw new IllegalArgumentException("Invalid storage key");
        return path;
    }
    public void store(String key, InputStream input) throws IOException {
        Files.createDirectories(root);
        Files.copy(input, resolve(key), StandardCopyOption.REPLACE_EXISTING);
    }
    public Resource load(String key) {
        try {
            Resource resource = new UrlResource(resolve(key).toUri());
            if (!resource.exists() || !resource.isReadable()) throw new IllegalArgumentException("Attachment file not found");
            return resource;
        } catch (IOException exception) { throw new IllegalArgumentException("Attachment file not found", exception); }
    }
    public void delete(String key) { try { Files.deleteIfExists(resolve(key)); } catch (IOException ignored) { } }
}
