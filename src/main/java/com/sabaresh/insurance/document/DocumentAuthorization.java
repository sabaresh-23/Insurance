package com.sabaresh.insurance.document;

import com.sabaresh.insurance.claim.ClaimAuthorization;
import com.sabaresh.insurance.policy.PolicyAuthorization;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component("documentAuthorization")
public class DocumentAuthorization {

    private final PolicyAuthorization policyAuthorization;
    private final ClaimAuthorization claimAuthorization;

    public DocumentAuthorization(
            PolicyAuthorization policyAuthorization,
            ClaimAuthorization claimAuthorization
    ) {
        this.policyAuthorization = policyAuthorization;
        this.claimAuthorization = claimAuthorization;
    }

    public boolean canAccessPolicy(Authentication authentication, String policyNumber) {
        return policyAuthorization.canRead(authentication, policyNumber);
    }

    public boolean canManagePolicy(Authentication authentication, String policyNumber) {
        return policyAuthorization.canEndorse(authentication, policyNumber);
    }

    public boolean canAccessClaim(Authentication authentication, String claimNumber) {
        return claimAuthorization.canRead(authentication, claimNumber);
    }

    public boolean canManageClaim(Authentication authentication, String claimNumber) {
        return claimAuthorization.canRead(authentication, claimNumber);
    }
}
