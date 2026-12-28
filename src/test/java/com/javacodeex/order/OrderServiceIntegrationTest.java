package com.javacodeex.order;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:order_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class OrderServiceIntegrationTest {

    private static final HttpServer INVENTORY = startInventory();
    private final HttpClient client = HttpClient.newHttpClient();

    @LocalServerPort
    int port;

    @DynamicPropertySource
    static void inventoryUrl(DynamicPropertyRegistry registry) {
        registry.add("inventory.service.url", () -> "http://127.0.0.1:" + INVENTORY.getAddress().getPort());
    }

    @AfterAll
    static void stopInventory() {
        INVENTORY.stop(0);
    }

    @Test
    void openApiContainsOrderEndpoint() throws Exception {
        var response = get("/v3/api-docs");
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("Order Service API", "/api/orders", "201", "409", "503");
    }

    @Test
    void swaggerUiIsAvailable() throws Exception {
        var response = get("/swagger-ui/index.html");
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("Swagger UI");
    }

    @Test
    void confirmsOrderWhenStockIsAvailable() throws Exception {
        var response = post("""
                {"productCode":"P1004","quantity":2,"price":75000}
                """);
        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(response.body()).contains("CONFIRMED", "P1004", "orderId");
    }

    @Test
    void rejectsInvalidQuantity() throws Exception {
        var response = post("""
                {"productCode":"P1004","quantity":0,"price":75000}
                """);
        assertThat(response.statusCode()).isEqualTo(400);
    }

    @Test
    void rejectsUnavailableProduct() throws Exception {
        var response = post("""
                {"productCode":"SOLDOUT","quantity":1,"price":100}
                """);
        assertThat(response.statusCode()).isEqualTo(409);
        assertThat(response.body()).contains("INSUFFICIENT_STOCK");
    }

    private HttpResponse<String> get(String path) throws Exception {
        return client.send(HttpRequest.newBuilder(uri(path)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String body) throws Exception {
        return client.send(HttpRequest.newBuilder(uri("/api/orders"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + port + path);
    }

    private static HttpServer startInventory() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/api/inventory/", exchange -> {
                boolean available = !exchange.getRequestURI().getPath().endsWith("/SOLDOUT");
                byte[] body = ("{\"productCode\":\"TEST\",\"productName\":\"Test Product\","
                        + "\"availableQuantity\":" + (available ? 50 : 0)
                        + ",\"available\":" + available + "}").getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                try (var output = exchange.getResponseBody()) {
                    output.write(body);
                }
            });
            server.start();
            return server;
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot start test inventory server", exception);
        }
    }
}
