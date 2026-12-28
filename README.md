# Order Service with Swagger – Spring Boot 4

A separate project based on [janandlead/order-service](https://github.com/janandlead/order-service). It preserves the existing order creation, validation, PostgreSQL persistence and OpenFeign inventory check, and adds Swagger UI and OpenAPI documentation. The original GitHub repository is not modified.

## Technology stack

- Java 21, Maven 3.9+
- Spring Boot 4.0.11 / Spring Framework 7
- Spring Cloud 2025.1.6 / OpenFeign
- Springdoc OpenAPI 3.0.3 (Spring MVC)
- Spring Data JPA, PostgreSQL
- H2 and a local HTTP inventory stub for integration tests only

## Architecture

```mermaid
flowchart LR
    Swagger["Swagger UI / Postman"] --> Order["Order Service :8081"]
    Order --> Feign["OpenFeign client"]
    Feign --> Inventory["Inventory Service :8082"]
    Order --> PostgreSQL[("PostgreSQL: orderdb_swagger")]
```

The Order Service owns the orders table. It checks inventory availability over HTTP and only saves an order if the product is available; it does not reserve or decrement stock. No circuit breaker or retry implementation has been added in this version.

## Run locally

1. Extract the ZIP and open this directory as a Maven project in IntelliJ IDEA or Eclipse.
2. Install Java 21 and Maven, and start PostgreSQL and your existing Inventory Service (port 8082).
3. Create a separate database to avoid changing data used by the original application:

   ```sql
   CREATE DATABASE orderdb_swagger;
   ```

4. Set the PostgreSQL password and optionally override the other environment variables. Example in Windows PowerShell:

   ```powershell
   $env:DB_USERNAME = "postgres"
   $env:DB_PASSWORD = "your-local-password"
   $env:DB_URL = "jdbc:postgresql://localhost:5432/orderdb_swagger"
   $env:INVENTORY_SERVICE_URL = "http://localhost:8082"
   mvn spring-boot:run
   ```

   On Linux/macOS:

   ```bash
   export DB_PASSWORD='your-local-password'
   mvn spring-boot:run
   ```

   By default the service listens on port 8081. Stop the original Order Service first, or set SERVER_PORT=8083 to run both services and update the gateway destination accordingly.

## Swagger UI and OpenAPI

- Swagger UI: http://localhost:8081/swagger-ui.html
- JSON API definition: http://localhost:8081/v3/api-docs
- YAML API definition: http://localhost:8081/v3/api-docs.yaml

The configuration class defines the API title, version, description and a relative server URL. Annotations document the Order Controller, request fields and responses.

To place an order in Swagger, select **Order Management**, then **POST /api/orders**, click **Try it out**, enter:

```json
{
  "productCode": "P1004",
  "quantity": 2,
  "price": 75000
}
```

Use a product code that exists in your Inventory Service and has sufficient stock.

| Status | Meaning |
| --- | --- |
| 201 | Order confirmed and saved |
| 400 | Invalid request |
| 409 | Product not found or insufficient stock |
| 503 | Inventory unavailable |

## Centralized Swagger through an existing API Gateway (optional)

For a Spring Cloud Gateway 5.x WebFlux application, add an additional documentation route to the existing route list, keeping your existing order API route:

```yaml
spring:
  cloud:
    gateway:
      server:
        webflux:
          routes:
            - id: order-service
              uri: http://localhost:8081
              predicates:
                - Path=/api/orders/**

            - id: order-service-docs
              uri: http://localhost:8081
              predicates:
                - Path=/order-service/v3/api-docs
              filters:
                - SetPath=/v3/api-docs

springdoc:
  swagger-ui:
    disable-swagger-default-url: true
    urls:
      - name: Order Service
        url: /order-service/v3/api-docs
```

The Gateway itself needs the separate `springdoc-openapi-starter-webflux-ui` dependency compatible with its own Spring Boot version (3.0.3 for Boot 4.0.x). Do not add that reactive starter to this MVC Order Service. Open http://localhost:8080/swagger-ui.html on the gateway. Existing inventory routes and configuration should remain in place.

## Tests

```bash
mvn clean verify
```

The integration tests use an in-memory H2 database and a stub inventory HTTP server; no PostgreSQL or Inventory Service is needed for tests. They exercise the OpenAPI JSON, Swagger UI, successful order creation, validation and insufficient stock.

The production configuration uses environment variables for credentials. Swagger is enabled for training; disable it or control access in production.

## References

- https://springdoc.org/
- https://docs.spring.io/spring-cloud-release/reference/2025.1/index.html
