package com.sabaresh.insurance.policy;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneOffset;

@Component
public class PolicyLifecycleScheduler {

    private final PolicyService policyService;
    private final EndorsementService endorsementService;

    public PolicyLifecycleScheduler(PolicyService policyService, EndorsementService endorsementService) {
        this.policyService = policyService;
        this.endorsementService = endorsementService;
    }

    @Scheduled(fixedDelayString = "${app.policy.lifecycle-scan-delay:60000}")
    public void advancePolicyLifecycle() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        policyService.advanceLifecycle(today);
        endorsementService.applyDueEndorsements(today);
    }
}
