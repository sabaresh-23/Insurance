package com.sabaresh.insurance.customer;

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

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CustomerController.class)
@Import({JwtSecurityConfiguration.class, CustomerAuthorization.class})
@TestPropertySource(properties = "app.security.jwt.secret-base64=bG9jYWwtZGV2ZWxvcG1lbnQtb25seS1zZWNyZXQta2V5LTMydGVzdA==")
class CustomerControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CustomerService customerService;

    @Test
    void anonymousRequestCannotSearchCustomerProfiles() throws Exception {
        mockMvc.perform(get("/api/v1/customers").param("query", "alex"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void authenticatedCustomerCannotUseStaffSearch() throws Exception {
        mockMvc.perform(get("/api/v1/customers").param("query", "alex"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "POLICY_AGENT")
    void policyAgentCanSearchCustomerProfiles() throws Exception {
        when(customerService.search("alex", 0, 20))
                .thenReturn(new CustomerPageResponse(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/v1/customers").param("query", "alex"))
                .andExpect(status().isOk());
    }
}
