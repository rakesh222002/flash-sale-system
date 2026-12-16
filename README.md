# Flash Sale System — System Design & Benchmarking Notes

This repository is an experimental local setup built to explore and understand distributed system design concepts and infrastructure components—such as atomic concurrency control, asynchronous event-driven persistence, the transactional outbox pattern, search indexing vs. source-of-truth storage, and local performance benchmarking—rather than a polished production project.

## High-Level Design (Redis + Kafka Flow & Outbox Search Sync)

The diagram below reflects the **Redis + Kafka** hot-path flow alongside how **PostgreSQL** (`products`, `orders`, `outbox_events`) and **Elasticsearch** interact:

```mermaid
flowchart TD
    Client["Client / JMeter"] -->|POST /orders/buy| API["catalog-service<br/>(Spring Boot)"]

    subgraph HotPath["Hot-Path Reservation & Async Order Persistence"]
        API -->|1. Atomic Lua Script<br/>check buyer, check stock, decrement| Redis[("Redis 8<br/>(stock & buyer set)")]
        API -->|"2. Publish reservation event<br/>key: productId"| Kafka[("Apache Kafka<br/>(KRaft mode)")]
        Kafka -->|3. Consume & persist| PG_Orders[("PostgreSQL 16<br/>orders table")]
    end

    subgraph OutboxAndSearch["Transactional Outbox Sync & Product Search"]
        PG_Products[("PostgreSQL 16<br/>products & outbox_events tables")]
        Cron["Scheduled Cron Job<br/>(Outbox Poller)"] -->|Poll unpublished events| PG_Products
        Cron -->|Push product updates| ES[("Elasticsearch 9<br/>(Search Index)")]
        Client -->|Search products| ES
        Client -->|Select searched product| API
        API -->|Fetch authoritative product info| PG_Products
    end
```

### How the Pieces Fit Together

* **Atomic reservation in Redis (Lua):**  Verifying available stock, and decrementing stock happen inside a single atomic Lua script, preventing overselling under concurrent requests.
* **Asynchronous order persistence via Kafka -> PostgreSQL (`orders`):** Downstream order creation and state updates flow through Kafka into the `orders` table so client-facing reservation requests do not block on synchronous database writes during bursts.
* **Transactional Outbox (`outbox_events`) + Cron Job -> Elasticsearch:** Changes to the `products` table record events in `outbox_events`. A scheduled cron job periodically polls `outbox_events` and pushes product updates to Elasticsearch to keep the search index in sync.
* **PostgreSQL (`products`) as source of truth:** Elasticsearch is used to make product search fast and convenient, while PostgreSQL (`products`) always remains the source of truth—when a user selects a searched product from Elasticsearch, the actual/authoritative product details are fetched from PostgreSQL.

## Benchmarked Cases for buying Products

### Case 1: Direct-to-DB

* **Flow:** Requests hit `catalog-service` and execute synchronous PostgreSQL operations directly against the database before returning a response.
* **Behavior:** Every request waits on database execution, locking, and commit/I/O before completing. Across a 300-request run, response times sit in the hundreds of milliseconds (`503 ms` median, `573 ms` p95, `603 ms` p99) with ~`212.62 req/s` throughput.

### Case 2: Redis + Kafka -> DB

* **Flow:** `catalog-service` performs atomic stock/buyer checks in Redis via Lua and publishes events to Kafka for asynchronous persistence into the PostgreSQL `orders` table.
* **Behavior:** Because the synchronous request path avoids waiting on PostgreSQL writes, latency drops into single-digit milliseconds (`2 ms` median, `2 ms` p95, `4 ms` p99) and throughput increases to ~`334.45 req/s` for the same 300-request workload.

## Performance Metrics (300 Requests, 0.0% Errors on Both Runs)

| Metric | Direct-to-DB | Redis + Kafka -> DB | Delta / Notes |
| :--- | :--- | :--- | :--- |
| **Samples** | `300` | `300` | Identical 300-request batch |
| **Average** | `394 ms` | `1 ms` | ~`394x` lower mean |
| **Median (`p50`)** | `503 ms` | `2 ms` | `-501 ms` |
| **90% Line (`p90`)** | `561 ms` | `2 ms` | `-559 ms` |
| **95% Line (`p95`)** | `573 ms` | `2 ms` | `-571 ms` (~`99.65%` reduction) |
| **99% Line (`p99`)** | `603 ms` | `4 ms` | `-599 ms` (~`99.34%` reduction) |
| **Min / Max** | `23 ms` / `792 ms` | `1 ms` / `8 ms` | Much tighter tail under load |
| **Error %** | `0.0%` | `0.0%` | No failed requests in either run |
| **Throughput** | `~212.62 /sec` | `~334.45 /sec` | ~`+57.3%` higher throughput |

*(Note: These measurements were collected locally on a personal machine using Docker Compose and JMeter; absolute numbers reflect local hardware and container limits rather than production cloud benchmarks.)*

## Container Resource Limits (Excluding Elasticsearch)

To keep local benchmark runs consistent and leave headroom for a future **Redis Cluster** experiment (where multiple Redis nodes would share a comparable total Redis memory/CPU budget), resource limits are configured on `postgres`, `redis`, `kafka`, and `catalog-service`, while `elasticsearch` is excluded from container resource caps:

| Service | CPU Limit | Memory Limit | Notes |
| :--- | :--- | :--- | :--- |
| `postgres` | `1.5` | `1G` | Source of truth (`products`, `orders`, and `outbox_events` tables) |
| `redis` | `0.75` | `384M` | `--maxmemory 256mb` with AOF enabled; sized so a multi-node Redis Cluster later can share a similar overall budget |
| `kafka` | `1.0` | `1G` | Single-node KRaft broker + controller |
| `catalog-service` | `2.0` | `1536M` | Spring Boot app with G1GC capped at 75% of container RAM |
| `elasticsearch` | *Unset* | *Unset* | Left untouched (`ES_JAVA_OPTS=-Xms512m -Xmx512m` in env) |

## Next Experiments

* **Redis Cluster Comparison:** Test a multi-node **Redis Cluster** setup under a similar total Redis CPU/memory budget to observe hash-tag slot routing and cluster behavior under contention.
* **Higher Sustained Load & Lag Tracking:** Scale JMeter tests beyond 300-request bursts while monitoring Kafka consumer lag, outbox cron sync latency, and PostgreSQL write drain rates.