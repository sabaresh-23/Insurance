package com.sabaresh.insurance.auth;

import java.time.Instant;

public record JwtTokenResponse(
        String accessToken,
        String tokenType,
        Instant expiresAt
) {
}
