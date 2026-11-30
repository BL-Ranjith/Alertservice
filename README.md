# Real-Time Portfolio Alerts - Microservices Architecture

This project implements the Real-Time Portfolio Alerts backend system using Spring Boot, Apache Kafka, and PostgreSQL / H2.

## Roadmap: Use Cases 8 to 10 (Event-Driven Architecture)

```
+-------------------------------------------------------------------------------+
|                               Kafka Event Bus                                 |
|                                                                               |
|   Topic: alert-threshold-events          Topic: stock-prices                  |
|   [Produced by US8 Service]              [Ingested from NSE / Yahoo Finance]   |
+-------------------+-----------------------------------+-----------------------+
                    |                                   |
                    v                                   v
+-------------------------------------------------------------------------------+
| [US8: Setting Thresholds]            [US9: Realtime Monitoring]               |
| - Authenticated User Sets +/- %       - Consumes live stock prices            |
| - Persists to Database (JPA)          - Stream API computes valuation         |
| - Publishes Threshold Events          - Checks if price crossed threshold     |
+-------------------------------------------------------------------------------+
                                                        |
                                                        v (Breach Detected)
                                       +----------------------------------------+
                                       | [US10: Send Alert Notification]        |
                                       | - Trigger alert generator              |
                                       | - Dispatch email alert to user         |
                                       +----------------------------------------+
```

---

## 1. US8: Setting Threshold for Alerts (COMPLETED)

### Goal
An authenticated user can set and update upper and lower thresholds for alerts.

### Business Rules & Flow
1. User sets or modifies upper and lower threshold for any stock ticker.
2. Thresholds are defined in **% of stock price**:
   - `upperThresholdPercent`: Positive percentage move (e.g. `+5.00%`).
   - `lowerThresholdPercent`: Negative percentage move (e.g. `-3.00%`).
3. Stored in Database (`alert_thresholds` table).
4. **Audit Logging**: All user actions are logged with timestamps, stock symbols, old vs new values.

---

## REST API Specification

| Method | Endpoint | Description | Status Code |
|---|---|---|---|
| `POST` | `/api/v1/alerts/thresholds` | Create/Set threshold for a user and stock | `201 Created` |
| `PUT` | `/api/v1/alerts/thresholds/users/{userId}/stocks/{stockSymbol}` | Update upper/lower thresholds | `200 OK` |
| `GET` | `/api/v1/alerts/thresholds/users/{userId}` | List all thresholds set by user | `200 OK` |
| `GET` | `/api/v1/alerts/thresholds/users/{userId}/stocks/{stockSymbol}` | Get threshold for specific stock | `200 OK` / `404 Not Found` |
| `DELETE` | `/api/v1/alerts/thresholds/users/{userId}/stocks/{stockSymbol}` | Delete threshold | `204 No Content` |

---

## Running the Application

### Option A: Run locally (with H2 in-memory DB)
```bash
cd alert-threshold-service
mvn spring-boot:run
```
Service runs at: `http://localhost:8081`  
H2 Console available at: `http://localhost:8081/h2-console` (JDBC URL: `jdbc:h2:mem:alertdb`, User: `sa`, Password: empty)

### Option B: Run with PostgreSQL (portfolio_alerts_db)
Make sure PostgreSQL is running on port 5432 and database `portfolio_alerts_db` exists:
```bash
cd alert-threshold-service
mvn spring-boot:run -Dspring-boot.run.profiles=postgres
```
Thresholds will be stored in PostgreSQL table `alert_thresholds` under `portfolio_alerts_db`.

---

## Testing with Postman
Import the file:
`RealTime_Portfolio_Alerts_US8.postman_collection.json` into Postman.

### Sample Request Payloads

#### 1. Set Threshold (POST `/api/v1/alerts/thresholds`)
```json
{
  "userId": "user101",
  "stockSymbol": "RELIANCE",
  "upperThresholdPercent": 5.00,
  "lowerThresholdPercent": -3.00
}
```

#### 2. Update Threshold (PUT `/api/v1/alerts/thresholds/users/user101/stocks/RELIANCE`)
```json
{
  "upperThresholdPercent": 7.50,
  "lowerThresholdPercent": -4.50
}
```

---

## Unit Testing and Code Coverage
Run tests and generate JaCoCo report:
```bash
mvn clean test
```
- **Tests run**: 24, Failures: 0, Errors: 0, Skipped: 0
- **Total Code Coverage**: **92%**
- HTML Report: `market-alert-service/target/site/jacoco/index.html`
