package com.sabaresh.insurance.integration;

import com.sabaresh.insurance.claim.ClaimResponse;
import com.sabaresh.insurance.claim.ClaimService;
import com.sabaresh.insurance.claim.ClaimStatus;
import com.sabaresh.insurance.policy.Policy;
import com.sabaresh.insurance.policy.PolicyRepository;
import com.sabaresh.insurance.shared.InvalidRequestException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ExternalClaimNoticeServiceTest {

    private static final String XML = """
            <InsuranceClaimNotice>
                <PolicyNumber>POL-1</PolicyNumber>
                <IncidentDate>2026-03-10</IncidentDate>
                <Description>Vehicle damage and repair costs were reported.</Description>
                <RequestedAmount>1250.00</RequestedAmount>
                <Currency>USD</Currency>
            </InsuranceClaimNotice>
            """;

    @Test
    void submitsAClaimAndReturnsAnAcknowledgement() {
        PolicyRepository policies = mock(PolicyRepository.class);
        ClaimService claims = mock(ClaimService.class);
        Policy policy = mock(Policy.class);
        when(policy.getCurrency()).thenReturn("USD");
        when(policies.findByPolicyNumberIgnoreCase("POL-1")).thenReturn(Optional.of(policy));
        when(claims.submit(any(), eq("partner@example.com"))).thenReturn(
                new ClaimResponse(
                        1L, "CLM-1", "POL-1", 7L, ClaimStatus.SUBMITTED,
                        LocalDate.parse("2026-03-10"), "Vehicle damage and repair costs were reported.",
                        new BigDecimal("1250.00"), null, Instant.now(), Instant.now()
                )
        );
        ExternalClaimNoticeService service = new ExternalClaimNoticeService(
                new ExternalClaimNoticeParser(), policies, claims
        );

        ExternalClaimAcknowledgement acknowledgement = service.receive(XML, "partner@example.com");

        assertEquals("CLM-1", acknowledgement.claimNumber());
        assertEquals("POL-1", acknowledgement.policyNumber());
        assertEquals(ClaimStatus.SUBMITTED, acknowledgement.status());
        verify(claims).submit(any(), eq("partner@example.com"));
    }

    @Test
    void rejectsCurrencyThatDoesNotMatchThePolicy() {
        PolicyRepository policies = mock(PolicyRepository.class);
        ClaimService claims = mock(ClaimService.class);
        Policy policy = mock(Policy.class);
        when(policy.getCurrency()).thenReturn("CAD");
        when(policies.findByPolicyNumberIgnoreCase("POL-1")).thenReturn(Optional.of(policy));
        ExternalClaimNoticeService service = new ExternalClaimNoticeService(
                new ExternalClaimNoticeParser(), policies, claims
        );

        assertThrows(InvalidRequestException.class, () -> service.receive(XML, "partner@example.com"));
        verify(claims, never()).submit(any(), any());
    }
}
