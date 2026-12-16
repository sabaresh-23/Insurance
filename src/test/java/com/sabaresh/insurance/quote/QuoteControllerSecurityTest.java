package com.sabaresh.insurance.quote;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.sabaresh.insurance.shared.CustomerAuthorization;
import com.sabaresh.insurance.shared.JwtSecurityConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(QuoteController.class)
@Import({JwtSecurityConfiguration.class, CustomerAuthorization.class, QuoteAuthorization.class})
@TestPropertySource(properties = "app.security.jwt.secret-base64=bG9jYWwtZGV2ZWxvcG1lbnQtb25seS1zZWNyZXQta2V5LTMydGVzdA==")
class QuoteControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private QuoteService quoteService;

    @MockitoBean
    private QuoteRepository quoteRepository;

    @Test
    @WithMockUser(roles = "POLICY_AGENT")
    void policyAgentCanCreateQuoteForCustomer() throws Exception {
        when(quoteService.createQuote(org.mockito.ArgumentMatchers.any(QuoteRequest.class)))
                .thenReturn(response());

        mockMvc.perform(post("/api/v1/quotes")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "customerId": 7,
                                  "productCode": "AUTO-01",
                                  "effectiveFrom": "2026-12-17",
                                  "effectiveTo": "2027-12-16",
                                  "riskInformation": {},
                                  "coverages": [
                                    { "coverageId": 2, "limit": 1000.00 }
                                  ]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"));
    }

    private QuoteResponse response() {
        return new QuoteResponse(
                1L,
                "Q-EXAMPLE",
                7L,
                "AUTO-01",
                QuoteStatus.PENDING_UNDERWRITING,
                LocalDate.of(2026, 12, 17),
                LocalDate.of(2027, 12, 16),
                Instant.parse("2027-01-16T00:00:00Z"),
                "USD",
                365,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                JsonNodeFactory.instance.objectNode(),
                JsonNodeFactory.instance.objectNode(),
                List.of(),
                Instant.parse("2026-12-16T00:00:00Z")
        );
    }
}
