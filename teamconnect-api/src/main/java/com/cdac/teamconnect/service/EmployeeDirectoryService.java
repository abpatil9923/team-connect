package com.cdac.teamconnect.service;

import com.cdac.teamconnect.dto.EmployeeDtos.DirectoryPerson;
import com.cdac.teamconnect.dto.EmployeeDtos.EmployeeProfile;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class EmployeeDirectoryService {
    private final JdbcTemplate jdbc;
    private final PresenceService presence;

    public EmployeeDirectoryService(JdbcTemplate jdbc, PresenceService presence) {
        this.jdbc = jdbc;
        this.presence = presence;
    }

    public List<DirectoryPerson> search(long currentEmployeeId, String rawQuery) {
        String query = rawQuery == null ? "" : rawQuery.trim().toLowerCase();
        String pattern = "%" + query + "%";
        List<DirectoryPerson> people = jdbc.query("""
            select employee_id, first_name, last_name, profile_image_url, designation, availability_status, availability_message
            from employees
            where is_active and employee_id <> ?
              and (? = '' or lower(first_name || ' ' || last_name) like ? or lower(employee_code) like ? or lower(email) like ?)
            order by lower(first_name), lower(last_name), employee_id
            limit 100
            """, (rs, row) -> new DirectoryPerson(rs.getLong("employee_id"), rs.getString("first_name"),
                rs.getString("last_name"), rs.getString("profile_image_url"), rs.getString("designation"), false,
                rs.getString("availability_status"), rs.getString("availability_message")),
            currentEmployeeId, query, pattern, pattern, pattern);
        return people.stream().map(person -> new DirectoryPerson(person.employeeId(), person.firstName(), person.lastName(),
            person.profileImageUrl(), person.designation(), presence.isOnline(person.employeeId()), person.availabilityStatus(), person.availabilityMessage())).toList();
    }

    public EmployeeProfile profile(long employeeId) {
        List<EmployeeProfile> profiles = jdbc.query("""
            select e.employee_id, e.first_name, e.last_name, e.email, d.department_name,
                   e.designation, e.profile_image_url, e.availability_status, e.availability_message, e.last_seen_at
            from employees e
            left join departments d on d.department_id = e.department_id
            where e.employee_id = ? and e.is_active
            """, (rs, row) -> new EmployeeProfile(rs.getLong("employee_id"), rs.getString("first_name"),
                rs.getString("last_name"), rs.getString("email"), rs.getString("department_name"),
                rs.getString("designation"), rs.getString("profile_image_url"), false,
                rs.getString("availability_status"), rs.getString("availability_message"), rs.getTimestamp("last_seen_at") == null ? null : rs.getTimestamp("last_seen_at").toInstant()), employeeId);
        if (profiles.isEmpty()) throw new ResponseStatusException(NOT_FOUND, "Employee not found");
        EmployeeProfile profile = profiles.get(0);
        return new EmployeeProfile(profile.employeeId(), profile.firstName(), profile.lastName(), profile.email(),
            profile.departmentName(), profile.designation(), profile.profileImageUrl(), presence.isOnline(employeeId),
            profile.availabilityStatus(), profile.availabilityMessage(), profile.lastSeenAt());
    }
}
