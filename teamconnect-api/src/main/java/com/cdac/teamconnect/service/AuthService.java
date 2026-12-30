package com.cdac.teamconnect.service;

import com.cdac.teamconnect.dto.AuthDtos;
import com.cdac.teamconnect.entity.Employee;
import com.cdac.teamconnect.entity.PasswordResetToken;
import com.cdac.teamconnect.exception.EmailAlreadyExistsException;
import com.cdac.teamconnect.exception.InvalidCredentialsException;
import com.cdac.teamconnect.exception.InvalidPasswordException;
import com.cdac.teamconnect.repository.EmployeeRepository;
import com.cdac.teamconnect.repository.PasswordResetTokenRepository;
import com.cdac.teamconnect.entity.EmployeeRole;
import com.cdac.teamconnect.entity.EmployeeRoleMapping;
import com.cdac.teamconnect.repository.EmployeeRoleMappingRepository;
import com.cdac.teamconnect.repository.EmployeeRoleRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.net.URLEncoder;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private static final String DEFAULT_ROLE = "EMPLOYEE";

    private final EmployeeRepository employees;
    private final EmployeeRoleRepository roles;
    private final EmployeeRoleMappingRepository roleMappings;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final PasswordResetTokenRepository resetTokens;
    private final JavaMailSender mailSender;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${app.password-reset.from}")
    private String resetMailFrom;
    @Value("${app.password-reset.url}")
    private String resetUrl;

    /** Register: check email, save employee, assign role, return token. */
    @Transactional
    public AuthDtos.AuthResponse register(AuthDtos.RegisterRequest request) {

        log.info("Entering register method");

        String email = normalize(request.email());

        // 1. Email must be unique
        if (employees.findByEmail(email).isPresent()) {
            throw new EmailAlreadyExistsException();
        }
        // BCrypt accepts at most 72 bytes
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new InvalidPasswordException("Password is too long");
        }

        // 2. Save the employee with a hashed password (never store plain text)
        Employee employee = new Employee();
        employee.setFirstName(request.firstName().trim());
        employee.setLastName(request.lastName().trim());
        employee.setEmail(email);
        employee.setPolicyChecked(request.policyChecked());
        employee.setPasswordHash(passwordEncoder.encode(request.password()));
        employee.setEmployeeCode("EMP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
        employees.save(employee);

        log.info("Register successful");

        // 3. Assign the default role. The client can never choose its own role
        EmployeeRole role = roles.findByRoleName(DEFAULT_ROLE)
                .orElseThrow(() -> new IllegalStateException("EMPLOYEE role is missing"));
        EmployeeRoleMapping mapping = new EmployeeRoleMapping();
        mapping.setEmployee(employee);
        mapping.setRole(role);
        roleMappings.save(mapping);

        log.info("role assigned successfully");

        log.info("exiting register method");

        // 4. Log the new user in
        return jwtService.createToken(employee, List.of(DEFAULT_ROLE));
    }

    /** Login: find by email, verify password, return token. */
    @Transactional
    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest request) {

        log.info("Entering login method");

        // Same error for every failure, so nobody can discover which emails exist
        Employee employee = employees.findByEmail(normalize(request.email()))
                .filter(Employee::isActive)
                .filter(e -> passwordEncoder.matches(request.password(), e.getPasswordHash()))
                .orElseThrow(InvalidCredentialsException::new);

        employee.setLastLoginAt(Instant.now()); // saved automatically at commit

        List<String> roleNames = roleMappings.findByEmployeeEmployeeId(employee.getEmployeeId())
                .stream()
                .map(m -> m.getRole().getRoleName())
                .toList();

        log.info("Exiting login method");

        return jwtService.createToken(employee, roleNames);
    }

    @Transactional
    public void forgotPassword(AuthDtos.ForgotPasswordRequest request) {
        employees.findByEmail(normalize(request.email())).filter(Employee::isActive).ifPresent(employee -> {
            resetTokens.deleteByEmployeeEmployeeId(employee.getEmployeeId());
            byte[] randomBytes = new byte[32];
            secureRandom.nextBytes(randomBytes);
            String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

            PasswordResetToken token = new PasswordResetToken();
            token.setEmployee(employee);
            token.setTokenHash(sha256(rawToken));
            token.setExpiresAt(Instant.now().plusSeconds(30 * 60));
            resetTokens.save(token);

            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(resetMailFrom);
            message.setTo(employee.getEmail());
            message.setSubject("Reset your TeamConnect password");
            message.setText("Use this link within 30 minutes to reset your password:\n"
                    + resetUrl + "?token=" + URLEncoder.encode(rawToken, StandardCharsets.UTF_8)
                    + "\n\nIf you did not request this, you can ignore this email.");
            mailSender.send(message);
        });
    }

    @Transactional
    public void resetPassword(AuthDtos.ResetPasswordRequest request) {
        if (request.newPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new InvalidPasswordException("Password is too long");
        }
        PasswordResetToken token = resetTokens.findByTokenHash(sha256(request.token()))
                .filter(t -> t.getUsedAt() == null && t.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new com.cdac.teamconnect.exception.ApiException(
                        org.springframework.http.HttpStatus.BAD_REQUEST, "Reset token is invalid or expired") {});
        token.getEmployee().setPasswordHash(passwordEncoder.encode(request.newPassword()));
        token.setUsedAt(Instant.now());
    }

    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    private String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
