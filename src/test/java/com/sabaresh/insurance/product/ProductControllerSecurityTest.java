package com.sabaresh.insurance.product;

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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductController.class)
@Import({JwtSecurityConfiguration.class, CustomerAuthorization.class})
@TestPropertySource(properties = "app.security.jwt.secret-base64=bG9jYWwtZGV2ZWxvcG1lbnQtb25seS1zZWNyZXQta2V5LTMydGVzdA==")
class ProductControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductService productService;

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void customerCannotCreateProduct() throws Exception {
        mockMvc.perform(post("/api/v1/products")
                        .contentType("application/json")
                        .content("""
                                {
                                  "productCode": "AUTO-01",
                                  "productName": "Automobile Protection",
                                  "productType": "AUTO",
                                  "coverageDetails": {},
                                  "eligibilityRules": {},
                                  "premiumConfiguration": {},
                                  "effectiveFrom": "2026-01-01",
                                  "coverages": []
                                }
                                """))
                .andExpect(status().isForbidden());
    }
}
