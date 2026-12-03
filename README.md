# Real-Time Portfolio Alerts — Market Alert Service (US8)

Backend microservice for **US8: Setting Threshold for Alerts**, built with **Java 21**, **Spring Boot 3.3.5**, **Spring Data JPA**, and **MySQL 8** (with H2 for unit/integration testing).

---

## Project Overview & User Story (US8)

### Goal
An authenticated user can set, update, view, and delete upper and lower alert thresholds for stocks in their portfolio.

### Business Rules & Flow
1. **Flexible Threshold Creation (`POST`)**:
   - Users can provide **only `upperThresholdPercent`**, **only `lowerThresholdPercent`**, or **both**.
   - If only `upperThresholdPercent` is provided (e.g. `+10.00%`), `lowerThresholdPercent` automatically defaults to the symmetric negative value (`-10.00%`).
   - If only `lowerThresholdPercent` is provided (e.g. `-8.00%`), `upperThresholdPercent` automatically defaults to the symmetric positive value (`+8.00%`).
   - Upper thresholds must be positive (`0.01%` to `500.00%`); lower thresholds must be negative (`-100.00%` to `-0.01%`).
2. **Flexible Partial Updates (`PUT`)**:
   - Users can update **only `upperThresholdPercent`**, **only `lowerThresholdPercent`**, or **both** at any time; the omitted side preserves its existing configured sign/value.
3. **Database Persistence (`alert_thresholds`)**:
   - Aligned with the platform `users`, `stocks`, and `holdings` schemas (`user_id` `VARCHAR(150)`, `stock_id` `BIGINT`, `ticker_symbol` `VARCHAR(30)`), enforcing uniqueness per `(user_id, stock_id)`.
4. **Comprehensive Audit Logging**:
   - All user actions (`CREATE_THRESHOLD`, `UPDATE_THRESHOLD`, `DELETE_THRESHOLD`) and REST requests are logged with `traceId` / `userId` MDC context into both console and `logs/audit-user-actions.log`.
5. **Frontend-Ready CORS & Descriptive Responses**:
   - Cross-Origin Resource Sharing (`CorsConfig`) is enabled for `/api/**`, and every endpoint (`POST`, `PUT`, `GET`, `DELETE`) returns a descriptive JSON response with a `message` field.

---

## Tech Stack

- **Language:** Java 21
- **Framework:** Spring Boot 3.3.5 (`spring-boot-starter-web`, `spring-boot-starter-data-jpa`, `spring-boot-starter-validation`)
- **Database:** MySQL 8 (`mysql-connector-j`), H2 in-memory database for tests
- **Logging:** SLF4J + Logback (`logback-spring.xml` with rolling application & audit logs)
- **Testing & Coverage:** JUnit 5, Mockito, Spring MockMvc, `@DataJpaTest`, JaCoCo `0.8.12`

---

## Project Structure

```text
Real_Time_Portfolio_Alerts/
├── README.md
└── market-alert-service/
    ├── pom.xml                                                # Maven dependencies & JaCoCo configuration
    ├── US8_Alert_Thresholds.postman_collection.json           # Postman collection for all US8 scenarios
    └── src/
        ├── main/
        │   ├── java/com/portfolio/alert/
        │   │   ├── AlertThresholdApplication.java             # Spring Boot entry point
        │   │   ├── config/
        │   │   │   └── CorsConfig.java                        # CORS configuration for frontend access
        │   │   ├── constants/
        │   │   │   └── ApiConstants.java                      # API version constants (v1)
        │   │   ├── controller/
        │   │   │   └── AlertThresholdController.java          # REST endpoints (POST, PUT, GET, DELETE)
        │   │   ├── dto/
        │   │   │   ├── CreateThresholdRequest.java            # Input payload for setting thresholds
        │   │   │   ├── UpdateThresholdRequest.java            # Input payload for updating thresholds
        │   │   │   ├── ThresholdResponse.java                 # Single threshold response with message
        │   │   │   ├── UserThresholdsResponse.java            # List response with count & message
        │   │   │   ├── DeleteThresholdResponse.java           # Delete confirmation response
        │   │   │   └── ErrorResponse.java                     # Standardized error response payload
        │   │   ├── entity/
        │   │   │   └── AlertThreshold.java                    # JPA entity mapped to alert_thresholds
        │   │   ├── exception/
        │   │   │   ├── DuplicateThresholdException.java       # 409 Conflict exception
        │   │   │   ├── InvalidThresholdException.java         # 400 Bad Request exception
        │   │   │   ├── ResourceNotFoundException.java         # 404 Not Found exception
        │   │   │   └── GlobalExceptionHandler.java            # Centralized @RestControllerAdvice handler
        │   │   ├── filter/
        │   │   │   └── CorrelationIdFilter.java               # Request MDC traceId & userId filter
        │   │   ├── mapper/
        │   │   │   └── ThresholdMapper.java                   # Entity <-> DTO conversions
        │   │   ├── repository/
        │   │   │   └── AlertThresholdRepository.java          # Spring Data JPA repository
        │   │   ├── service/
        │   │   │   ├── AlertThresholdService.java             # Service contract
        │   │   │   └── AlertThresholdServiceImpl.java         # Business logic & audit logging
        │   │   ├── util/
        │   │   │   └── ThresholdHelper.java                   # Input normalization helpers
        │   │   └── validator/
        │   │       └── ThresholdValidator.java                # Sign validation & symmetric defaults
        │   └── resources/
        │       ├── application.properties                     # Server, MySQL, CORS & logging config
        │       └── logback-spring.xml                         # Console, file & AUDIT_LOGGER config
        └── test/
            ├── java/com/portfolio/alert/
            │   ├── controller/
            │   │   └── AlertThresholdControllerTest.java      # WebMvcTest controller unit tests
            │   ├── dto/
            │   │   └── DtoAndEntityTest.java                  # Entity, DTO & error handler tests
            │   ├── repository/
            │   │   └── AlertThresholdRepositoryTest.java      # DataJpaTest CRUD & query tests
            │   ├── service/
            │   │   └── AlertThresholdServiceTest.java         # Service & partial update unit tests
            │   ├── util/
            │   │   └── ThresholdHelperTest.java               # Normalization utility tests
            │   └── validator/
            │       └── ThresholdValidatorTest.java            # Validation & default resolution tests
            └── resources/
                └── application.properties                     # H2 test datasource configuration
```

---

## Database Schema (`alert_thresholds`)

Aligned with the existing `users`, `stocks`, and `holdings` tables:

| Column | Type | Constraints | Notes |
|---|---|---|---|
| `id` | `BIGINT` | `PRIMARY KEY AUTO_INCREMENT` | Surrogate key |
| `user_id` | `VARCHAR(150)` | `NOT NULL` | Matches `holdings.user_id` / `users.email` |
| `stock_id` | `BIGINT` | `NOT NULL` | Matches `holdings.stock_id` / `stocks.id` |
| `ticker_symbol` | `VARCHAR(30)` | `NOT NULL` | Matches `stocks.ticker_symbol` |
| `upper_threshold_percent` | `DECIMAL(6,2)` | `NOT NULL` | Positive % move (e.g. `10.00`) |
| `lower_threshold_percent` | `DECIMAL(6,2)` | `NOT NULL` | Negative % move (e.g. `-10.00`) |
| `created_at` | `DATETIME(6)` | `NOT NULL` | Auto-populated on insert |
| `updated_at` | `DATETIME(6)` | `NOT NULL` | Auto-updated on save |

- **Unique Key:** `uk_user_stock_threshold` (`user_id`, `stock_id`)
- **Indexes:** `idx_threshold_stock_id` (`stock_id`), `idx_threshold_ticker` (`ticker_symbol`)

---

## REST API Specification

Base URL: `http://localhost:8081/api/v1/alerts/thresholds`

| Method | Endpoint | Description | Status Code |
|---|---|---|---|
| `POST` | `/api/v1/alerts/thresholds` | Set threshold (upper, lower, or both) | `201 Created` |
| `PUT` | `/api/v1/alerts/thresholds/users/{userId}/stocks/{stockId}` | Update upper, lower, or both thresholds | `200 OK` |
| `GET` | `/api/v1/alerts/thresholds/users/{userId}` | Get all thresholds for a user | `200 OK` |
| `GET` | `/api/v1/alerts/thresholds/users/{userId}/stocks/{stockId}` | Get threshold for a user & stock | `200 OK` / `404 Not Found` |
| `DELETE` | `/api/v1/alerts/thresholds/users/{userId}/stocks/{stockId}` | Delete threshold with confirmation | `200 OK` |

### Sample Payloads

**Create Threshold (`POST /api/v1/alerts/thresholds`)**
```json
{
  "userId": "user101@example.com",
  "stockId": 1,
  "tickerSymbol": "RELIANCE",
  "upperThresholdPercent": 10.00,
  "lowerThresholdPercent": -10.00
}
```
*(You can also omit either `upperThresholdPercent` or `lowerThresholdPercent` — the omitted side defaults symmetrically.)*

**Response (`201 Created`):**
```json
{
  "message": "Threshold created successfully for ticker 'RELIANCE' (stockId=1): upper=+10.00%, lower=-10.00%.",
  "id": 1,
  "userId": "user101@example.com",
  "stockId": 1,
  "tickerSymbol": "RELIANCE",
  "upperThresholdPercent": 10.00,
  "lowerThresholdPercent": -10.00,
  "createdAt": "2026-12-03T15:54:00",
  "updatedAt": "2026-12-03T15:54:00"
}
```

**Partial Update (`PUT /api/v1/alerts/thresholds/users/user101@example.com/stocks/1`)**
```json
{
  "upperThresholdPercent": 15.00
}
```

---

## Running Locally

1. Ensure **MySQL 8** is running on `localhost:3306` (database `portfolio_alerts_db` is auto-created if missing).
2. Configure MySQL credentials in `market-alert-service/src/main/resources/application.properties` (or via environment variables `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`).
3. Start the service:
   ```bash
   cd market-alert-service
   mvn spring-boot:run
   ```
4. Import `market-alert-service/US8_Alert_Thresholds.postman_collection.json` into Postman to test all endpoints.

---

## Unit Tests & Code Coverage

```bash
cd market-alert-service
mvn clean test
```

- **Tests Run:** `33` (`Failures: 0`, `Errors: 0`, `Skipped: 0`)
- **JaCoCo Code Coverage:** **96%** instructions (`1,644 / 1,696`), **91%** branches (`31 / 34`)
- **Coverage Report:** `market-alert-service/target/site/jacoco/index.html`
