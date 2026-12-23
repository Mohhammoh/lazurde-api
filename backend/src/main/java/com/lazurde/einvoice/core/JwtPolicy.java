package com.lazurde.einvoice.core;

import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.*;

public final class JwtPolicy {
    private JwtPolicy() {}
    public static OAuth2TokenValidator<Jwt> validator(String issuer, String audience) {
        OAuth2TokenValidator<Jwt> requiredClaims = token -> {
            boolean valid = token.getAudience().contains(audience)
                && token.getExpiresAt() != null && token.getSubject() != null && !token.getSubject().isBlank();
            return valid ? OAuth2TokenValidatorResult.success() : OAuth2TokenValidatorResult.failure(
                new OAuth2Error("invalid_token", "Required token claims are invalid", null));
        };
        return new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(issuer), requiredClaims);
    }
}
