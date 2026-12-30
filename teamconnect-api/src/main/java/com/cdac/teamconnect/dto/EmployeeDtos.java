package com.cdac.teamconnect.dto;

public final class EmployeeDtos {
    private EmployeeDtos() {}

    public record DirectoryPerson(long employeeId, String firstName, String lastName,
                                  String profileImageUrl, String designation, boolean online,
                                  String availabilityStatus, String availabilityMessage) {}

    public record EmployeeProfile(long employeeId, String firstName, String lastName,
                                  String email, String departmentName, String designation,
                                  String profileImageUrl, boolean online, String availabilityStatus, String availabilityMessage,
                                  java.time.Instant lastSeenAt) {}
}
