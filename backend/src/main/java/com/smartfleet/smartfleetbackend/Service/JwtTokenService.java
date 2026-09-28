package com.smartfleet.smartfleetbackend.Service;

import com.smartfleet.smartfleetbackend.Config.JwtConfig;
import com.smartfleet.smartfleetbackend.entity.User;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class JwtTokenService {

    public static final long TOKEN_LIFETIME_SECONDS = 8 * 60 * 60;

    private final JwtEncoder jwtEncoder;

    public JwtTokenService(JwtEncoder jwtEncoder) {
        this.jwtEncoder = jwtEncoder;
    }

    public String issueToken(User user, String roleName, Long driverId) {
        Instant issuedAt = Instant.now();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(JwtConfig.ISSUER)
                .subject(user.getUserId().toString())
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(TOKEN_LIFETIME_SECONDS, ChronoUnit.SECONDS))
                .claim("username", user.getUsername())
                .claim("roles", List.of(roleName.toUpperCase()));

        if (driverId != null) {
            claims.claim("driverId", driverId);
        }

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims.build()))
                .getTokenValue();
    }
}
