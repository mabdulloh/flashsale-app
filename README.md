# Flash Sale Service

A small Spring Boot demo application implementing a flash-sale (limited stock) purchase flow using Redis for atomic stock checks (via a Lua script) and Kafka for asynchronous order processing. The project includes observability (Prometheus + Grafana), database migrations (Flyway + Postgres), and is designed to be runnable locally or via Docker Compose for end-to-end testing.

Key features
- Atomic stock check & decrement using a Redis Lua script (`src/main/resources/scripts/decrement_stock.lua`).
- Prevents duplicate purchases per user within a short time window (user lock key in Redis).
- Writes an order event to Kafka (`flash_sale_orders`) for downstream processing.
- Prometheus metrics exposed via Spring Actuator.
- Uses Flyway for database migrations and HikariCP for connection pooling.

Quick start (with Docker Compose)

This repository includes a `docker-compose.yml` that brings up Postgres, Redis, Redpanda (Kafka-compatible), Prometheus and Grafana together with the application.

1. Build and start everything with Docker Compose:

```bash
docker compose up --build
```

2. The application will be available on http://localhost:8080

Useful services
- Application: http://localhost:8080
- Prometheus: http://localhost:9090
- Grafana: http://localhost:3000 (anonymous access enabled in compose)

Run locally (without Docker)

Prerequisites: JDK 21, Gradle (or use the wrapper), Redis, Kafka (or Redpanda), Postgres for Flyway.

Build and run:

```bash
./gradlew build
# run the jar
java -jar build/libs/*-SNAPSHOT.jar

# or use the gradle bootRun task for development
./gradlew bootRun
```

Configuration
- All runtime configuration is in `src/main/resources/application.properties` and supports environment variable overrides. Important env vars used in `docker-compose.yml`:
  - SPRING_DATASOURCE_URL (default: jdbc:postgresql://localhost:5432/flash_sale_db)
  - SPRING_DATASOURCE_USERNAME / SPRING_DATASOURCE_PASSWORD
  - SPRING_KAFKA_BOOTSTRAP_SERVERS
  - REDIS_HOST / REDIS_PORT

Endpoints
- POST /api/v1/buy
  - Request: JSON body matching `PurchaseRequest` (productId, userId, etc.)
  - Response: `PurchaseResponse` with a status (SUCCESS, FAILED, ERROR)
  - Example curl:

```bash
curl -X POST http://localhost:8080/api/v1/buy \
  -H "Content-Type: application/json" \
  -d '{"productId": "product-1", "userId": "user-123"}'
```

Behavior
- The app uses a Lua script (`decrement_stock.lua`) executed on Redis to perform an atomic check: verify the user hasn't already bought, check stock, decrement stock and set a temporary user lock key.
- On success, an `OrderEvent` is published to Kafka topic `flash_sale_orders` and the API returns HTTP 202 Accepted.
- On failure (out of stock or duplicate purchase) the API returns HTTP 409 Conflict.

Testing
- Unit and integration tests use JUnit + Testcontainers to spin up Postgres, Kafka and Redis when needed.

Run tests:

```bash
./gradlew test
```

Monitoring
- Prometheus metrics are exposed at `/actuator/prometheus` (Spring Actuator). The `docker-compose.yml` includes a Prometheus service configured with `prometheus.yml`.
- Grafana dashboards are provided under `grafana/` and served by the Grafana container in compose.

Project structure (high level)
- src/main/java - application code (controllers, services, DTOs)
- src/main/resources/scripts - Redis Lua scripts (decrement_stock.lua)
- src/main/resources/db/migrations - Flyway SQL migrations
- docker-compose.yml - ready-to-run stack for local development/demo

Notes & tips
- The app is intentionally minimal and focuses on demonstrating safe, high-throughput flash-sale patterns: atomic operations in Redis and asynchronous, durable order processing with Kafka.
- You can replace Redpanda with a Kafka cluster by updating `SPRING_KAFKA_BOOTSTRAP_SERVERS`.
- The Lua script sets a short-lived key to prevent the same user buying multiple times in a short window; adjust TTL (`setex` duration) as needed.



Stress testing with Locust
-------------------------

This project includes a prepared Python virtual environment for load testing under `load_test/` (so dependencies are localized to the project). A Locust test script is already present at `load_test/locustfile.py`.

Quick steps (using the provided venv):

```bash
# move into the load_test directory
cd load_test

# activate the included venv
source bin/activate

# run the Locust web UI (default: http://localhost:8089)
locust -f locustfile.py --host=http://localhost:8080
```

Open the web UI at http://localhost:8089, set number of users and spawn rate, and start the test. The Locust script targets the purchase endpoint `POST /api/v1/buy`.

Headless mode (useful for CI or automated runs):

```bash
locust -f locustfile.py --host=http://localhost:8080 --headless -u 1000 -r 100 -t 10m --csv=locust-results
```

Seeding stock before a stress test
- If you're running the app locally (not in docker), use a redis client to set the initial stock key, for example:

```bash
# using redis-cli
redis-cli SET product:stock:product-1 100
```

- If using Docker Compose (default stack), seed Redis from the host by exec'ing into the container:

```bash
docker compose up -d
docker exec -it redis redis-cli SET product:stock:product-1 100
```

Tips
- Monitor Prometheus/Grafana while running the test to see application and JVM metrics.
- Start with a small number of users and ramp up to find the breaking point.
- Use the headless command to capture reproducible CSV outputs for benchmarking.


Architecture
------------

The core idea: perform fast, atomic checks in Redis to handle high concurrency at the edge, then enqueue order processing to Kafka so downstream systems can handle eventual consistency and heavier I/O (DB writes, fulfillment).


### Architecture overview

![Architecture diagram](./architecture.png)

### Sequence diagram

![Sequence diagram](./sequence.png)