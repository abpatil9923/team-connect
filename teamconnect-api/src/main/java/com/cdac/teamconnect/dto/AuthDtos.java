package com.cdac.teamconnect.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;

/** Request and response bodies for authentication. */
public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank(message = "First name is required")
            @Size(max = 100, message = "First name must be at most 100 characters")
            @Pattern(regexp = "\\p{L}+", message = "First name must contain letters only") String firstName,
            @NotBlank(message = "Last name is required")
            @Size(max = 100, message = "Last name must be at most 100 characters")
            @Pattern(regexp = "\\p{L}+", message = "Last name must contain letters only") String lastName,
            @NotBlank(message = "Email is required") @Email(message = "Email must be a valid email address")
            @Pattern(regexp = "^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?)+$",
                    message = "Email must be a valid email address")
            @Size(max = 255, message = "Email must be at most 255 characters") String email,
            @NotBlank(message = "Password is required")
            @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters") String password,
            @NotNull(message = "Policy acceptance is required")
            @AssertTrue(message = "You must accept the terms and privacy policy") Boolean policyChecked)
    {
    }

    public record LoginRequest(
            @NotBlank(message = "Email is required") @Email(message = "Email must be a valid email address")
            @Pattern(regexp = "^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?)+$", message = "Email must be a valid email address")
            @Size(max = 255, message = "Email must be at most 255 characters") String email,
            @NotBlank(message = "Password is required")
            @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters") String password) {
    }

    public record ForgotPasswordRequest(
            @NotBlank(message = "Email is required") @Email(message = "Email must be a valid email address")
            @Pattern(regexp = "^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?)+$", message = "Email must be a valid email address")
            @Size(max = 255, message = "Email must be at most 255 characters") String email) {
    }

    public record ResetPasswordRequest(
            @NotBlank(message = "Reset token is required") String token,
            @NotBlank(message = "New password is required")
            @Size(min = 8, max = 72, message = "New password must be between 8 and 72 characters") String newPassword) {
    }

    public record AuthResponse(String accessToken, String tokenType, long expiresInSeconds) {
    }

    public record ProfileResponse(
            Long employeeId, String employeeCode, String firstName, String lastName, String email,
            Long departmentId, String departmentName, String profileImageUrl, String designation,
            boolean active, boolean policyChecked, Instant lastLoginAt, Instant lastSeenAt, Instant createdAt,
            Instant updatedAt, List<String> roles) {
    }
}
