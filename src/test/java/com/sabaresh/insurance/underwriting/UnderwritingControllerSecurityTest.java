package com.sabaresh.insurance.underwriting;

import com.sabaresh.insurance.shared.JwtSecurityConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UnderwritingController.class)
@Import(JwtSecurityConfiguration.class)
@TestPropertySource(properties = "app.security.jwt.secret-base64=bG9jYWwtZGV2ZWxvcG1lbnQtb25seS1zZWNyZXQta2V5LTMydGVzdA==")
class UnderwritingControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UnderwritingService underwritingService;

    @Test
    @WithMockUser(roles = "POLICY_AGENT")
    void policyAgentCannotManuallyApproveAnUnderwritingCase() throws Exception {
        mockMvc.perform(post("/api/v1/underwriting/cases/4/approve")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "reason": "Reviewed supporting documents"
                                }
                                """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(underwritingService);
    }
}
