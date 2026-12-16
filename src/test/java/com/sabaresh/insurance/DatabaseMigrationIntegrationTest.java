package com.sabaresh.insurance;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
class DatabaseMigrationIntegrationTest {

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
            .withDatabaseName("insurance")
            .withUsername("insurance")
            .withPassword("integration-test-password");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MockMvc mockMvc;

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add(
                "app.security.jwt.secret-base64",
                () -> "bG9jYWwtZGV2ZWxvcG1lbnQtb25seS1zZWNyZXQta2V5LTMydGVzdA=="
        );
        registry.add("app.document.storage-directory", () -> "target/test-document-storage");
        registry.add("app.policy.lifecycle-scan-delay", () -> "3600000");
    }

    @Test
    void appliesAllFlywayMigrationsIncludingDocumentMetadata() {
        Integer successfulMigrations = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE success = TRUE",
                Integer.class
        );
        Integer documentTableCount = jdbcTemplate.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM information_schema.tables
                        WHERE table_schema = DATABASE()
                          AND table_name = 'insurance_document'
                        """,
                Integer.class
        );
        String latestMigration = jdbcTemplate.queryForObject(
                """
                        SELECT version
                        FROM flyway_schema_history
                        WHERE success = TRUE
                        ORDER BY installed_rank DESC
                        LIMIT 1
                        """,
                String.class
        );

        assertThat(successfulMigrations).isEqualTo(11);
        assertThat(documentTableCount).isEqualTo(1);
        assertThat(latestMigration).isEqualTo("11");
        Integer varcharColumnCount = jdbcTemplate.queryForObject(
                """
                        SELECT COUNT(*)
                        FROM information_schema.columns
                        WHERE table_schema = DATABASE()
                          AND data_type = 'varchar'
                          AND (
                              (table_name = 'customer_address'
                                  AND column_name = 'country_code'
                                  AND character_maximum_length = 2)
                              OR (table_name IN (
                                      'insurance_quote',
                                      'insurance_policy',
                                      'policy_version',
                                      'policy_renewal'
                                  )
                                  AND column_name = 'currency'
                                  AND character_maximum_length = 3)
                              OR (table_name = 'insurance_document'
                                  AND column_name = 'sha256'
                                  AND character_maximum_length = 64)
                              OR (table_name = 'insurance_document'
                                  AND column_name = 'storage_key'
                                  AND character_maximum_length = 36)
                          )
                        """,
                Integer.class
        );
        assertThat(varcharColumnCount).isEqualTo(7);
    }

    @Test
    void publishesTheVersionedOpenApiSpecification() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.version").value("v1"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.paths['/api/v1/integrations/claims'].post").exists());
    }
}
