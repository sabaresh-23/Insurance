package com.sabaresh.insurance.shared;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfiguration {

    @Bean
    OpenAPI insuranceOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Insurance Policy Management API")
                        .version("v1")
                        .description("""
                                Demonstration API for customer, product, quote, underwriting, policy, claim,
                                document, and ACORD-inspired integration workflows. Business and actuarial
                                rules are simplified and are not regulatory or ACORD certification guidance.
                                """))
                .components(new Components()
                        .addSecuritySchemes("bearerAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }
}
