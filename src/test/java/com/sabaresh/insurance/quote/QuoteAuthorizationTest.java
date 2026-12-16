package com.sabaresh.insurance.quote;

import com.sabaresh.insurance.shared.CustomerAuthorization;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class QuoteAuthorizationTest {

    private final QuoteRepository quoteRepository = mock(QuoteRepository.class);
    private final QuoteAuthorization authorization = new QuoteAuthorization(
            quoteRepository,
            new CustomerAuthorization()
    );

    @Test
    void customerCanReadOnlyTheirOwnQuote() {
        when(quoteRepository.findCustomerIdByQuoteId(4L)).thenReturn(Optional.of(17L));
        JwtAuthenticationToken ownIdentity = customerIdentity(17L);
        JwtAuthenticationToken otherIdentity = customerIdentity(18L);

        assertTrue(authorization.canAccess(ownIdentity, 4L));
        assertFalse(authorization.canAccess(otherIdentity, 4L));
        assertTrue(authorization.canCreate(ownIdentity, 17L));
        assertFalse(authorization.canCreate(otherIdentity, 17L));
    }

    @Test
    void underwriterCanReadQuotesAndCreateIsRestrictedToCustomerOrPolicyStaff() {
        var underwriter = new UsernamePasswordAuthenticationToken(
                "underwriter",
                "n/a",
                List.of(new SimpleGrantedAuthority("ROLE_UNDERWRITER"))
        );
        var policyAgent = new UsernamePasswordAuthenticationToken(
                "agent",
                "n/a",
                List.of(new SimpleGrantedAuthority("ROLE_POLICY_AGENT"))
        );

        assertTrue(authorization.canAccess(underwriter, 100L));
        assertFalse(authorization.canCreate(underwriter, 17L));
        assertTrue(authorization.canCreate(policyAgent, 17L));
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
