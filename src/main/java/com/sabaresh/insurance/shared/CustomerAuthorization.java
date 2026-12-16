package com.sabaresh.insurance.shared;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

@Component("customerAuthorization")
public class CustomerAuthorization {

    public boolean canRead(Authentication authentication, Long customerId) {
        return hasAnyRole(authentication, "ADMIN", "POLICY_AGENT", "UNDERWRITER")
                || ownsCustomerRecord(authentication, customerId);
    }

    public boolean canManage(Authentication authentication, Long customerId) {
        return hasAnyRole(authentication, "ADMIN", "POLICY_AGENT")
                || ownsCustomerRecord(authentication, customerId);
    }

    private boolean ownsCustomerRecord(Authentication authentication, Long customerId) {
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)
                || !hasAnyRole(authentication, "CUSTOMER")) {
            return false;
        }
        Object tokenCustomerId = jwtAuthentication.getToken().getClaim("customerId");
        return tokenCustomerId instanceof Number customerClaim && customerId.equals(customerClaim.longValue());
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
