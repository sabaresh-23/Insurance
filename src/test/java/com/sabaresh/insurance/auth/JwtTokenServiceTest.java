package com.sabaresh.insurance.auth;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JwtTokenServiceTest {

    @Test
    void tokenContainsExpectedIdentityRoleAndCustomerClaim() {
        SecretKey key = new SecretKeySpec(new byte[32], "HmacSHA256");
        JwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        JwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        JwtTokenService service = new JwtTokenService(encoder, Duration.ofMinutes(15));

        JwtTokenResponse response = service.createToken("member@example.com", UserRole.CUSTOMER, 42L);
        Jwt token = decoder.decode(response.accessToken());

        assertEquals("member@example.com", token.getSubject());
        assertEquals("CUSTOMER", token.getClaimAsString("role"));
        assertEquals(42L, ((Number) token.getClaim("customerId")).longValue());
        assertEquals(response.expiresAt(), token.getExpiresAt());
    }
}
