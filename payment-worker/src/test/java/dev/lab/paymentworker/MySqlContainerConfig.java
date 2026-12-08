package dev.lab.paymentworker;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.mysql.MySQLContainer;

/** Real MySQL for tests, same version as docker-compose.yml. @ServiceConnection wires the datasource to it. */
@TestConfiguration(proxyBeanMethods = false)
class MySqlContainerConfig {

    @Bean
    @ServiceConnection
    MySQLContainer mysql() {
        return new MySQLContainer("mysql:9.7.4");
    }
}
