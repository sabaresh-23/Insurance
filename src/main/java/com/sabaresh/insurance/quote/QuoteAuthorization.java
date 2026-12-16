package com.sabaresh.insurance.quote;

import com.sabaresh.insurance.shared.CustomerAuthorization;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

@Component("quoteAuthorization")
public class QuoteAuthorization {

    private final QuoteRepository quoteRepository;
    private final CustomerAuthorization customerAuthorization;

    public QuoteAuthorization(QuoteRepository quoteRepository, CustomerAuthorization customerAuthorization) {
        this.quoteRepository = quoteRepository;
        this.customerAuthorization = customerAuthorization;
    }

    public boolean canCreate(Authentication authentication, Long customerId) {
        return customerAuthorization.canManage(authentication, customerId);
    }

    public boolean canAccess(Authentication authentication, Long quoteId) {
        if (hasAnyRole(authentication, "ADMIN", "POLICY_AGENT", "UNDERWRITER")) {
            return true;
        }
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
            return false;
        }
        Long customerId = claimAsLong(jwtAuthentication.getToken().getClaim("customerId"));
        return customerId != null
                && quoteRepository.findCustomerIdByQuoteId(quoteId)
                .filter(customerId::equals)
                .isPresent();
    }

    private Long claimAsLong(Object claim) {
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
