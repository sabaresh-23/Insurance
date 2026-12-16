package com.sabaresh.insurance.shared;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CustomerAuthorizationTest {

    private final CustomerAuthorization authorization = new CustomerAuthorization();

    @Test
    void customerCanManageOnlyTheirOwnRecord() {
        JwtAuthenticationToken ownIdentity = customerIdentity(17L);
        JwtAuthenticationToken otherIdentity = customerIdentity(18L);

        assertTrue(authorization.canManage(ownIdentity, 17L));
        assertFalse(authorization.canManage(ownIdentity, 18L));
        assertFalse(authorization.canManage(otherIdentity, 17L));
    }

    @Test
    void underwriterCanReadButCannotManageCustomerRecords() {
        var underwriter = new UsernamePasswordAuthenticationToken(
                "underwriter",
                "n/a",
                List.of(new SimpleGrantedAuthority("ROLE_UNDERWRITER"))
        );

        assertTrue(authorization.canRead(underwriter, 17L));
        assertFalse(authorization.canManage(underwriter, 17L));
    }

    private JwtAuthenticationToken customerIdentity(Long customerId) {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "HS256")
                .subject("customer@example.com")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .claim("role", "CUSTOMER")
                .claim("customerId", customerId)
                .build();
        return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER")));
    }
}
