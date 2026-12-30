package com.cdac.teamconnect.controller;

import com.cdac.teamconnect.dto.EmployeeDtos.DirectoryPerson;
import com.cdac.teamconnect.dto.EmployeeDtos.EmployeeProfile;
import com.cdac.teamconnect.service.EmployeeDirectoryService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class EmployeeDirectoryController {
    private final EmployeeDirectoryService directory;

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
}
