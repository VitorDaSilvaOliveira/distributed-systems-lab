package dev.lab.configserver;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.config.server.EnableConfigServer;

/**
 * Centralized configuration. Services ask for "{application}/{profile}" at startup and receive the shared
 * file (config/application.yml) plus their own (config/{application}.yml). Connection details and
 * credentials live here, as placeholders the client resolves against its own environment.
 */
@SpringBootApplication
@EnableConfigServer
public class ConfigServerApplication {
    public static void main(String[] args) {
        SpringApplication.run(ConfigServerApplication.class, args);
    }
}
