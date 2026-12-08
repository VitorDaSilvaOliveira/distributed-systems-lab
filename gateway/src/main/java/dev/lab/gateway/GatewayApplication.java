package dev.lab.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Single entry point. Clients call /api/...; the gateway looks the target service up in the registry
 * (lb://order-api) and spreads the requests over its instances. The routes are in application.yml.
 */
@SpringBootApplication
public class GatewayApplication {
    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}
