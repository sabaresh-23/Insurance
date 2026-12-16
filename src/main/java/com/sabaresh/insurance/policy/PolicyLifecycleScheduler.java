package com.sabaresh.insurance.policy;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneOffset;

@Component
public class PolicyLifecycleScheduler {

    private final PolicyService policyService;
    private final EndorsementService endorsementService;
    private final CancellationService cancellationService;
    private final RenewalService renewalService;
    private final int renewalOfferDays;

    public PolicyLifecycleScheduler(
            PolicyService policyService,
            EndorsementService endorsementService,
            CancellationService cancellationService,
            RenewalService renewalService,
            @Value("${app.policy.renewal-offer-days:30}") int renewalOfferDays
    ) {
        this.policyService = policyService;
        this.endorsementService = endorsementService;
        this.cancellationService = cancellationService;
        this.renewalService = renewalService;
        this.renewalOfferDays = renewalOfferDays;
    }

    @Scheduled(fixedDelayString = "${app.policy.lifecycle-scan-delay:60000}")
    public void advancePolicyLifecycle() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        endorsementService.applyDueEndorsements(today);
        cancellationService.applyDueCancellations(today);
        policyService.advanceLifecycle(today);
        renewalService.expireOffers(today);
        renewalService.generateUpcomingOffers(today, renewalOfferDays);
    }
}
