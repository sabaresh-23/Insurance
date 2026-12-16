package com.sabaresh.insurance.integration;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component("integrationAuthorization")
public class IntegrationAuthorization {

    private static final Set<String> ALLOWED_ROLES = Set.of(
            "ROLE_ADMIN", "ROLE_POLICY_AGENT", "ROLE_CLAIMS_ADJUSTER"
    );

    public boolean canSubmitClaimNotice(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(ALLOWED_ROLES::contains);
    }
}
