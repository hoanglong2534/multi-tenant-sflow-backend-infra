package com.doan.sflow.auth.security;

import lombok.RequiredArgsConstructor;
import java.time.Instant;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class JwtService {
  private final JwtEncoder encoder;

  public record IssuedToken(String value, Instant issuedAt) {}

  public IssuedToken issueTenantToken(Long userId, String tenantCode, long expireSeconds) {
    return issue(userId, tenantCode, expireSeconds, null);
  }

  public IssuedToken issuePlatformToken(Long adminId, long expireSeconds) {
    return issue(adminId, null, expireSeconds, null);
  }

  public Long extractUserId(Jwt jwt) {
    return Long.valueOf(jwt.getSubject());
  }

  public String extractTenantCode(Jwt jwt) {
    return jwt.getClaimAsString("tenant");
  }

  public IssuedToken issue(Long id, String tenant, long seconds, String sessionId) {
    Instant now = Instant.now();
    JwtClaimsSet.Builder claims =
        JwtClaimsSet.builder()
            .subject(id.toString())
            .issuedAt(now)
            .expiresAt(now.plusSeconds(seconds));
    if (tenant != null) claims.claim("tenant", tenant);
    if (sessionId != null) claims.claim("sid", sessionId);
    JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
    String value = encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    return new IssuedToken(value, now);
  }
}
