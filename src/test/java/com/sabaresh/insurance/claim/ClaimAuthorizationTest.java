package com.sabaresh.insurance.claim;

import com.sabaresh.insurance.policy.PolicyRepository;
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

class ClaimAuthorizationTest {

    @Test
    void customersCanOnlyFileAndReadClaimsForTheirOwnPolicies() {
        ClaimRepository claimRepository = mock(ClaimRepository.class);
        PolicyRepository policyRepository = mock(PolicyRepository.class);
        ClaimAuthorization authorization = new ClaimAuthorization(claimRepository, policyRepository);
        JwtAuthenticationToken customer = token("ROLE_CUSTOMER", 7L);
        when(policyRepository.findCustomerIdByPolicyNumberIgnoreCase("POL-OWN"))
                .thenReturn(Optional.of(7L));
        when(policyRepository.findCustomerIdByPolicyNumberIgnoreCase("POL-OTHER"))
                .thenReturn(Optional.of(8L));
        when(claimRepository.findCustomerIdByClaimNumber("CLM-OWN")).thenReturn(Optional.of(7L));
        when(claimRepository.findCustomerIdByClaimNumber("CLM-OTHER")).thenReturn(Optional.of(8L));

        assertTrue(authorization.canFile(customer, "POL-OWN"));
        assertFalse(authorization.canFile(customer, "POL-OTHER"));
        assertTrue(authorization.canRead(customer, "CLM-OWN"));
        assertFalse(authorization.canRead(customer, "CLM-OTHER"));
        assertTrue(authorization.canSearch(customer, "POL-OWN"));
        assertFalse(authorization.canSearch(customer, null));
        assertFalse(authorization.canManage(customer));
    }

    @Test
    void staffClaimRolesAreScopedToTheirTasks() {
        ClaimAuthorization authorization = new ClaimAuthorization(
                mock(ClaimRepository.class),
                mock(PolicyRepository.class)
        );
        JwtAuthenticationToken adjuster = token("ROLE_CLAIMS_ADJUSTER", null);
        JwtAuthenticationToken agent = token("ROLE_POLICY_AGENT", null);

        assertTrue(authorization.canSearch(adjuster, null));
        assertTrue(authorization.canRead(adjuster, "CLM-1"));
        assertTrue(authorization.canManage(adjuster));
        assertTrue(authorization.canFile(agent, "POL-1"));
        assertFalse(authorization.canManage(agent));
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
