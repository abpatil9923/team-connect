package com.cdac.teamconnect.attachment;

import java.io.IOException;
import java.io.InputStream;
import org.springframework.core.io.Resource;

public interface AttachmentStorage {
    void store(String key, InputStream input) throws IOException;
    Resource load(String key);
    void delete(String key);
}
