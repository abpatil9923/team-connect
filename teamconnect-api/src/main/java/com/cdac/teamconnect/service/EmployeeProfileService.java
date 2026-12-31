package com.cdac.teamconnect.service;


import com.cdac.teamconnect.entity.Employee;
import com.cdac.teamconnect.repository.EmployeeRepository;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Service
public class EmployeeProfileService {
    private static final long MAX_BYTES = 2 * 1024 * 1024;
    private static final String URL_PREFIX = "/api/profile-images/";

    private final EmployeeRepository employees;
    private final Path dir;

    public EmployeeProfileService(EmployeeRepository employees,
                                  @Value("${app.profile.storage-dir}") String dir) {
        this.employees = employees;
        this.dir = Path.of(dir).toAbsolutePath().normalize();
    }

    @Transactional
    public void update(long employeeId, MultipartFile file) {
        Employee employee = employees.findById(employeeId)
                .filter(Employee::isActive)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Employee not found"));
        if (file != null && !file.isEmpty()) {
            employee.setProfileImageUrl(URL_PREFIX + store(file));
        }
    }

    public Resource load(String name) {
        if (!name.matches("[0-9a-f-]{36}\\.(png|jpg)")) {
            throw new ResponseStatusException(NOT_FOUND);
        }
        Resource resource = new FileSystemResource(dir.resolve(name));
        if (!resource.exists()) throw new ResponseStatusException(NOT_FOUND);
        return resource;
    }

    private String store(MultipartFile file) {
        if (file.getSize() > MAX_BYTES) {
            throw new ResponseStatusException(PAYLOAD_TOO_LARGE, "Image must be 2 MB or smaller");
        }
        try {
            String name = UUID.randomUUID() + "." + detectType(file);
            Files.createDirectories(dir);
            Files.write(dir.resolve(name), file.getBytes());
            return name;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // Checks the file content, not the file name or Content-Type
    private String detectType(MultipartFile file) throws IOException {
        try (ImageInputStream in = ImageIO.createImageInputStream(file.getInputStream())) {
            var readers = ImageIO.getImageReaders(in);
            if (readers.hasNext()) {
                ImageReader reader = readers.next();
                try {
                    String format = reader.getFormatName().toLowerCase();
                    if (format.equals("png")) return "png";
                    if (format.equals("jpeg")) return "jpg";
                } finally {
                    reader.dispose();
                }
            }
        }
        throw new ResponseStatusException(BAD_REQUEST, "Use a JPG or PNG image");
    }
}
