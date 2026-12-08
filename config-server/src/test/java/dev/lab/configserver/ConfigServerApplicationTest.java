package dev.lab.configserver;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConfigServerApplicationTest {

    @LocalServerPort
    private int port;

    private String get(String path) throws Exception {
        return HttpClient.newHttpClient()
                .send(
                        HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                                .build(),
                        HttpResponse.BodyHandlers.ofString())
                .body();
    }

    @Test
    void servesTheServiceFileAndTheSharedOne() throws Exception {
        var body = get("/order-api/default");

        assertThat(body).contains("jdbc:postgresql"); // config/order-api.yml
        assertThat(body).contains("eureka.client.service-url.defaultZone"); // config/application.yml
    }

    @Test
    void leavesPlaceholdersForTheClient() throws Exception {
        assertThat(get("/payment-worker/default")).contains("${DB_URL:jdbc:mysql://localhost:3306/payments}");
    }
}
