package com.sabaresh.insurance.claim;

import com.sabaresh.insurance.policy.PolicyRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

@Component("claimAuthorization")
public class ClaimAuthorization {

    private final ClaimRepository claimRepository;
    private final PolicyRepository policyRepository;

    public ClaimAuthorization(ClaimRepository claimRepository, PolicyRepository policyRepository) {
        this.claimRepository = claimRepository;
        this.policyRepository = policyRepository;
    }

    public boolean canFile(Authentication authentication, String policyNumber) {
        if (hasAnyRole(authentication, "ADMIN", "POLICY_AGENT")) {
            return true;
        }
        Long customerId = customerId(authentication);
        return customerId != null
                && policyRepository.findCustomerIdByPolicyNumberIgnoreCase(policyNumber)
                .filter(customerId::equals)
                .isPresent();
    }

    public boolean canRead(Authentication authentication, String claimNumber) {
        if (hasAnyRole(authentication, "ADMIN", "CLAIMS_ADJUSTER")) {
            return true;
        }
        Long customerId = customerId(authentication);
        return customerId != null
                && claimRepository.findCustomerIdByClaimNumber(claimNumber)
                .filter(customerId::equals)
                .isPresent();
    }

    public boolean canSearch(Authentication authentication, String policyNumber) {
        if (hasAnyRole(authentication, "ADMIN", "CLAIMS_ADJUSTER")) {
            return true;
        }
        if (policyNumber == null) {
            return false;
        }
        Long customerId = customerId(authentication);
        return customerId != null
                && policyRepository.findCustomerIdByPolicyNumberIgnoreCase(policyNumber)
                .filter(customerId::equals)
                .isPresent();
    }

    public boolean canManage(Authentication authentication) {
        return hasAnyRole(authentication, "ADMIN", "CLAIMS_ADJUSTER");
    }

    private Long customerId(Authentication authentication) {
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)
                || !hasAnyRole(authentication, "CUSTOMER")) {
            return null;
        }
        Object claim = jwtAuthentication.getToken().getClaim("customerId");
        return claim instanceof Number number ? number.longValue() : null;
    }

    private boolean hasAnyRole(Authentication authentication, String... roles) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(authority -> {
                    for (String role : roles) {
                        if (authority.equals("ROLE_" + role)) {
                            return true;
                        }
                    }
                    return false;
                });
    }
}
