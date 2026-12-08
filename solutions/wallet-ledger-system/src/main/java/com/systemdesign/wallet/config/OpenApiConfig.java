package com.systemdesign.wallet.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI walletLedgerOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Double-Entry Wallet & Ledger System API")
                        .version("1.0.0")
                        .description("Thread-safe, idempotent, double-entry in-memory wallet and ledger service (INR)"));
    }
}