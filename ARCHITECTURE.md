# SAMARPIT IRANIWADI — Distributed Architecture Demo Guide

This repository's `docker-compose.yml` wires all 7 production scaling components around the Java 17 / Apache Tomcat 10.1 / MySQL 8.0 application while keeping every optional component gracefully degradable (so standalone local Tomcat and single-service cloud deploys like Railway continue running with zero extra dependencies).

```mermaid
flowchart LR
    U[Browser / Mobile] --> N["Nginx Edge\nCDN Cache + Load Balancer + Rate Limiter\n:8080"]
    N --> A1["Tomcat 10.1 (app1)"]
    N --> A2["Tomcat 10.1 (app2)"]
    A1 --> DB[("MySQL 8.0\nPrimary DB")]
    A2 --> DB
    A1 --> R[("Redis 7\nCache & Rate Limits")]
    A2 --> R
    A1 --> Q["RabbitMQ\nsabha.events queue"]
    A2 --> Q
    A1 --> ES["Elasticsearch 8\nsamarpit_bhulku index"]
    A2 --> ES
    A1 --> S3[("MinIO / S3\nsamarpit-media bucket")]
    A2 --> S3
```

## Components & Endpoints (`docker compose up --build`)

| Component | Service | Port / URL | What It Does in This App |
| --- | --- | --- | --- |
| **CDN + Load Balancer + Rate Limiter** | `nginx` | http://localhost:8080 | Caches `/assets/*` (`X-Cache-Status: HIT/MISS`), load-balances across `app1` & `app2` (`X-Upstream-Server`), and rate-limits `/login`, `/register`, and general traffic (`429`) |
| **App Rate Limiter** | `RateLimitFilter` | All `POST` routes | Distributed per-IP sliding window backed by Redis (`X-RateLimit-Limit`, `X-RateLimit-Remaining`), with in-memory fallback |
| **Redis** | `redis` | `localhost:6379` | Caches hot Bhulku counts (`sabha:children:count`) and stores shared rate-limit counters across `app1` & `app2` |
| **RabbitMQ** | `rabbitmq` | http://localhost:15672 (`guest` / `guest`) | Buffers async domain events (`sabha.created`, `sabha.updated`, `sabha.ended`, `bhulku.*`) in durable queue `sabha.events` |
| **Elasticsearch** | `elasticsearch` | http://localhost:9200 | Indexes Bhulku profiles (`samarpit_bhulku`) and powers typo-tolerant fuzzy search on `/bhulku?q=...` (falls back to MySQL `LIKE` if offline) |
| **Primary DB** | `db` (MySQL 8.0) | `localhost:3306` | Transactional source of truth (`users`, `children`, `sabhas`, `attendance`, `activity_logs`, `calendar_reminders`) |
| **Object Storage (S3)** | `minio` | Console: http://localhost:9001 (`minioadmin` / `minioadmin123`) | S3-compatible bucket `samarpit-media` archiving Sabha `.ics` calendar files via AWS SigV4 (`S3StorageService`) |

## Quick Verification Commands (Once Running in Docker)

```bash
# 1. Inspect health of all connected components & which Tomcat replica answered
curl -i http://localhost:8080/health

# 2. Verify CDN static asset cache (first request MISS, second request HIT)
curl -I http://localhost:8080/assets/css/styles.css
curl -I http://localhost:8080/assets/css/styles.css

# 3. Inspect Elasticsearch Bhulku index
curl http://localhost:9200/samarpit_bhulku/_search?pretty
```
