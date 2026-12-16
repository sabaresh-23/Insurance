package com.sabaresh.insurance.integration;

import com.sabaresh.insurance.shared.JwtSecurityConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ExternalClaimNoticeController.class)
@Import({JwtSecurityConfiguration.class, IntegrationAuthorization.class})
@TestPropertySource(properties = "app.security.jwt.secret-base64=bG9jYWwtZGV2ZWxvcG1lbnQtb25seS1zZWNyZXQta2V5LTMydGVzdA==")
class ExternalClaimNoticeControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ExternalClaimNoticeService noticeService;

    @MockitoBean
    private ExternalClaimAcknowledgementWriter acknowledgementWriter;

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void customersCannotSubmitExternalClaimNotices() throws Exception {
        mockMvc.perform(post("/api/v1/integrations/claims")
                        .contentType(MediaType.APPLICATION_XML)
                        .content("<InsuranceClaimNotice/>"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(noticeService, acknowledgementWriter);
    }
}
