package com.stockflow.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    OpenAPI stockflowApi() {
        return new OpenAPI()
                .info(new Info().title("StockFlow API").version("1.0")
                        .description("Inventory, sales, purchasing and customer accounts. Obtain a 30-minute JWT from POST /api/auth/login and use Authorize. Roles and customer ownership are enforced on the server. Documentation calls modify real data. No payments are collected."))
                .servers(List.of(new Server().url("/").description("Current backend")))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")));
    }
}
