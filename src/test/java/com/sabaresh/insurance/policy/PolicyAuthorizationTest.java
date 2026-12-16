package com.sabaresh.insurance.policy;

import com.sabaresh.insurance.quote.QuoteRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PolicyAuthorizationTest {

    @Test
    void customersCanIssueOnlyTheirOwnQuotesAndSearchOnlyTheirOwnPolicies() {
        PolicyRepository policyRepository = mock(PolicyRepository.class);
        QuoteRepository quoteRepository = mock(QuoteRepository.class);
        PolicyAuthorization authorization = new PolicyAuthorization(policyRepository, quoteRepository);
        JwtAuthenticationToken customer = customerToken(7L);
        when(quoteRepository.findCustomerIdByQuoteId(21L)).thenReturn(Optional.of(7L));
        when(quoteRepository.findCustomerIdByQuoteId(22L)).thenReturn(Optional.of(8L));
        when(policyRepository.findCustomerIdByPolicyNumberIgnoreCase("POL-21")).thenReturn(Optional.of(7L));
        when(policyRepository.findCustomerIdByPolicyNumberIgnoreCase("POL-22")).thenReturn(Optional.of(8L));

        assertTrue(authorization.canIssue(customer, 21L));
        assertFalse(authorization.canIssue(customer, 22L));
        assertTrue(authorization.canRead(customer, "POL-21"));
        assertFalse(authorization.canRead(customer, "POL-22"));
        assertTrue(authorization.canEndorse(customer, "POL-21"));
        assertFalse(authorization.canEndorse(customer, "POL-22"));
        assertTrue(authorization.canSearch(customer, 7L));
        assertFalse(authorization.canSearch(customer, 8L));
        assertFalse(authorization.canSearch(customer, null));
    }

    @Test
    void policyStaffCanIssueAndSearchWithoutCustomerFilter() {
        PolicyAuthorization authorization = new PolicyAuthorization(
                mock(PolicyRepository.class),
                mock(QuoteRepository.class)
        );
        JwtAuthenticationToken agent = token("ROLE_POLICY_AGENT", null);

        assertTrue(authorization.canIssue(agent, 21L));
        assertTrue(authorization.canRead(agent, "POL-21"));
        assertTrue(authorization.canEndorse(agent, "POL-21"));
        assertTrue(authorization.canSearch(agent, null));
    }

    private JwtAuthenticationToken customerToken(Long customerId) {
        return token("ROLE_CUSTOMER", customerId);
    }

    private JwtAuthenticationToken token(String role, Long customerId) {
        Jwt.Builder builder = Jwt.withTokenValue("test-token")
                .header("alg", "HS256")
                .subject("person@example.com");
        if (customerId != null) {
            builder.claim("customerId", customerId);
        }
        return new JwtAuthenticationToken(
                builder.build(),
                List.of(new SimpleGrantedAuthority(role))
        );
    }
}
