package com.cdac.teamconnect.repository;

import java.util.Optional;

import com.cdac.teamconnect.entity.EmployeeRole;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmployeeRoleRepository extends JpaRepository<EmployeeRole, Long> {
    Optional<EmployeeRole> findByRoleName(String roleName);
}
