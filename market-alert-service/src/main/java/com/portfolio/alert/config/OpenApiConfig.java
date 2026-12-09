package com.portfolio.alert.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI / Swagger UI configuration for market-alert-service.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI marketAlertOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Market Alert Service API")
                        .version("v1")
                        .description("REST APIs for Alert Thresholds (US8), Real-time Portfolio Valuation (US9), "
                                + "and RabbitMQ / SMTP Email Alerts (US10)."));
    }
}
