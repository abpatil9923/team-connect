package com.cdac.teamconnect.service;

import com.cdac.teamconnect.dto.AuthDtos;
import com.cdac.teamconnect.entity.Employee;
import com.cdac.teamconnect.exception.ApiException;
import com.cdac.teamconnect.repository.EmployeeRepository;
import com.cdac.teamconnect.repository.EmployeeRoleMappingRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProfileService {

    private final EmployeeRepository employees;
    private final EmployeeRoleMappingRepository roleMappings;

    @Transactional(readOnly = true)
    public AuthDtos.ProfileResponse getProfile(Long employeeId) {
        Employee employee = employees.findById(employeeId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Employee not found") {});
        Long departmentId = employee.getDepartment() == null ? null : employee.getDepartment().getDepartmentId();
        String departmentName = employee.getDepartment() == null ? null : employee.getDepartment().getDepartmentName();
        List<String> roleNames = roleMappings.findByEmployeeEmployeeId(employeeId).stream()
                .map(mapping -> mapping.getRole().getRoleName())
                .toList();
        return new AuthDtos.ProfileResponse(employee.getEmployeeId(), employee.getEmployeeCode(),
                employee.getFirstName(), employee.getLastName(), employee.getEmail(), departmentId,
                departmentName, employee.getProfileImageUrl(), employee.getDesignation(), employee.isActive(),
                employee.isPolicyChecked(), employee.getLastLoginAt(), employee.getLastSeenAt(), employee.getCreatedAt(),
                employee.getUpdatedAt(), roleNames);
    }
}
