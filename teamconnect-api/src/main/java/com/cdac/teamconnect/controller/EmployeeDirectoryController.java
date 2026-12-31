package com.cdac.teamconnect.controller;

import com.cdac.teamconnect.dto.EmployeeDtos.DirectoryPerson;
import com.cdac.teamconnect.dto.EmployeeDtos.EmployeeProfile;
import com.cdac.teamconnect.service.EmployeeDirectoryService;
import java.util.List;
import java.util.Map;

import com.cdac.teamconnect.service.EmployeeProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequiredArgsConstructor
public class EmployeeDirectoryController {
    private final EmployeeDirectoryService directory;

    private final EmployeeProfileService profiles;

    @GetMapping("/api/employees")
    public List<DirectoryPerson> search(@AuthenticationPrincipal Jwt jwt,
                                        @RequestParam(defaultValue = "") String query) {
        String normalized = query.trim();
        if (normalized.length() > 100) normalized = normalized.substring(0, 100);
        return directory.search(Long.parseLong(jwt.getSubject()), normalized);
    }

    @GetMapping("/api/employees/{employeeId}")
    public EmployeeProfile profile(@PathVariable long employeeId) {
        return directory.profile(employeeId);
    }


    @PutMapping(value = "/api/employees/{employeeId}",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public EmployeeProfile update(@AuthenticationPrincipal Jwt jwt,
                                  @PathVariable long employeeId,
                                  @RequestPart("data") Map<String, String> data,
                                  @RequestPart(value = "file", required = false) MultipartFile file) {
        if (Long.parseLong(jwt.getSubject()) != employeeId) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can update only your profile");
        }
        if (!data.isEmpty()) { // no text field is editable yet
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Field is read-only");
        }
        profiles.update(employeeId, file);
        return directory.profile(employeeId);
    }

    @GetMapping("/api/profile-images/{name}")
    public ResponseEntity<Resource> image(@PathVariable String name) {
        Resource resource = profiles.load(name);
        MediaType type = name.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
        return ResponseEntity.ok().contentType(type).body(resource);
    }
}
