package com.doan.sflow.security;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

public class AccessTokenRevocationValidator implements OAuth2TokenValidator<Jwt> {
  private static final OAuth2Error REVOKED =
      new OAuth2Error("invalid_token", "Access token has been revoked", null);

  private final AccessTokenRevocationStore store;

  public AccessTokenRevocationValidator(AccessTokenRevocationStore store) {
    this.store = store;
  }

  @Override
  public OAuth2TokenValidatorResult validate(Jwt token) {
    Long userId = parseSubject(token.getSubject());
    if (userId == null) return OAuth2TokenValidatorResult.failure(REVOKED);
    String tenant = token.getClaimAsString("tenant");
    if (store.isRevoked(tenant, userId, token.getIssuedAt())) {
      return OAuth2TokenValidatorResult.failure(REVOKED);
    }
    return OAuth2TokenValidatorResult.success();
  }

  private Long parseSubject(String subject) {
    if (subject == null || subject.isBlank()) return null;
    try {
      return Long.valueOf(subject);
    } catch (NumberFormatException ex) {
      return null;
    }
  }
}
