package com.sabaresh.insurance.policy;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class PolicyLifecycleScheduler {

    private final PolicyService policyService;

    public PolicyLifecycleScheduler(PolicyService policyService) {
        this.policyService = policyService;
    }

    @Scheduled(fixedDelayString = "${app.policy.lifecycle-scan-delay:60000}")
    public void advancePolicyLifecycle() {
        policyService.advanceLifecycle();
    }
}
