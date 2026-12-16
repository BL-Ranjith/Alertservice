package com.portfolio.alert.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * OpenAPI / Swagger UI configuration for market-alert-service (works locally and behind Render HTTPS proxy).
 */
@Configuration
public class OpenApiConfig {

    @Value("${app.swagger.server-url:}")
    private String swaggerServerUrl;

    @Bean
    public OpenAPI marketAlertOpenAPI() {
        List<Server> servers = new ArrayList<>();
        if (swaggerServerUrl != null && !swaggerServerUrl.isBlank()) {
            servers.add(new Server()
                    .url(swaggerServerUrl.replaceAll("/+$", ""))
                    .description("Deployed Render Server"));
        }
        // Relative root "/" ensures Swagger UI uses the browser's current HTTPS origin on Render
        servers.add(new Server()
                .url("/")
                .description("Current Host (Render HTTPS / Local)"));

        return new OpenAPI()
                .servers(servers)
                .info(new Info()
                        .title("Market Alert Service API")
                        .version("v1")
                        .description("REST APIs for Alert Thresholds (US8), Real-time Portfolio Valuation (US9), "
                                + "RabbitMQ / SMTP Email Alerts & History (US10), and Intelligent Market Event Detection (US12).")
                        .contact(new Contact().name("Portfolio Alerts Team")));
    }
}
