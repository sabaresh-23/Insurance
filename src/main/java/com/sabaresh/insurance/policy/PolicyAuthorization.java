package com.sabaresh.insurance.policy;

import com.sabaresh.insurance.quote.QuoteRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

@Component("policyAuthorization")
public class PolicyAuthorization {

    private final PolicyRepository policyRepository;
    private final QuoteRepository quoteRepository;

    public PolicyAuthorization(PolicyRepository policyRepository, QuoteRepository quoteRepository) {
        this.policyRepository = policyRepository;
        this.quoteRepository = quoteRepository;
    }

    public boolean canIssue(Authentication authentication, Long quoteId) {
        if (hasAnyRole(authentication, "ADMIN", "POLICY_AGENT")) {
            return true;
        }
        Long customerId = customerId(authentication);
        return customerId != null
                && quoteRepository.findCustomerIdByQuoteId(quoteId).filter(customerId::equals).isPresent();
    }

    public boolean canRead(Authentication authentication, String policyNumber) {
        if (hasAnyRole(authentication, "ADMIN", "POLICY_AGENT", "UNDERWRITER", "CLAIMS_ADJUSTER")) {
            return true;
        }
        Long customerId = customerId(authentication);
        return customerId != null
                && policyRepository.findCustomerIdByPolicyNumberIgnoreCase(policyNumber)
                .filter(customerId::equals)
                .isPresent();
    }

    public boolean canEndorse(Authentication authentication, String policyNumber) {
        if (hasAnyRole(authentication, "ADMIN", "POLICY_AGENT")) {
            return true;
        }
        Long customerId = customerId(authentication);
        return customerId != null
                && policyRepository.findCustomerIdByPolicyNumberIgnoreCase(policyNumber)
                .filter(customerId::equals)
                .isPresent();
    }

    public boolean canSearch(Authentication authentication, Long customerId) {
        if (hasAnyRole(authentication, "ADMIN", "POLICY_AGENT", "UNDERWRITER", "CLAIMS_ADJUSTER")) {
            return true;
        }
        Long authenticatedCustomerId = customerId(authentication);
        return customerId != null && customerId.equals(authenticatedCustomerId);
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
