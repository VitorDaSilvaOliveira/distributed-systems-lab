package dev.lab.paymentworker;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.rabbitmq.RabbitMQContainer;
import org.testcontainers.utility.MountableFile;

/**
 * Real RabbitMQ for tests, same version as docker-compose.yml, loaded with the lab's topology
 * (rabbitmq/definitions.json): the tests exercise the real retry and dead-letter policies.
 */
@TestConfiguration(proxyBeanMethods = false)
class RabbitMqContainerConfig {

    @Bean
    @ServiceConnection
    RabbitMQContainer rabbitmq() {
        return new RabbitMQContainer("rabbitmq:4.4.1-management")
                // The user declared in definitions.json.
                .withAdminUser("lab")
                .withAdminPassword("lab")
                .withCopyFileToContainer(
                        MountableFile.forHostPath("../rabbitmq/rabbitmq.conf"), "/etc/rabbitmq/conf.d/20-lab.conf")
                .withCopyFileToContainer(
                        MountableFile.forHostPath("../rabbitmq/definitions.json"), "/etc/rabbitmq/definitions.json");
    }
}
