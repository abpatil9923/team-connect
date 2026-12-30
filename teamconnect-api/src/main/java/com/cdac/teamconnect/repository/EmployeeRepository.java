package com.cdac.teamconnect.repository;

import java.util.Optional;

import com.cdac.teamconnect.entity.Employee;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {
    Optional<Employee> findByEmail(String email);
    boolean existsByEmployeeCode(String employeeCode);
}
