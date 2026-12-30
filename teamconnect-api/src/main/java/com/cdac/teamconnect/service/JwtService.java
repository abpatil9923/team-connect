package com.cdac.teamconnect.service;


import com.cdac.teamconnect.dto.AuthDtos;
import com.cdac.teamconnect.entity.Employee;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/** Creates signed access tokens. Validation is done by Spring Security (see SecurityConfig). */
@Service
public class JwtService {

    private final JwtEncoder jwtEncoder;
    private final long lifetimeSeconds;

    public JwtService(JwtEncoder jwtEncoder,
                      @Value("${app.jwt.access-token-minutes}") long minutes) {
        this.jwtEncoder = jwtEncoder;
        this.lifetimeSeconds = minutes * 60;
    }

    public AuthDtos.AuthResponse createToken(Employee employee, List<String> roles) {
        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(String.valueOf(employee.getEmployeeId())) // who the user is
                .claim("email", employee.getEmail())
                .claim("roles", roles)                             // used for authorization
                .issuedAt(now)
                .expiresAt(now.plusSeconds(lifetimeSeconds))
                .build();

        // The header must say HS256 because we sign with a shared secret
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();

        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AuthDtos.AuthResponse(token, "Bearer", lifetimeSeconds);
    }
}
