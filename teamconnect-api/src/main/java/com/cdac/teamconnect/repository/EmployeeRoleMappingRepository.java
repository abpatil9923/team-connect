package com.cdac.teamconnect.repository;

import java.util.List;

import com.cdac.teamconnect.entity.EmployeeRoleMapping;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmployeeRoleMappingRepository extends JpaRepository<EmployeeRoleMapping, Long> {
    List<EmployeeRoleMapping> findByEmployeeEmployeeId(Long employeeId);
}
