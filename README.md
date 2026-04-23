# Atlas Ledger

Atlas Ledger is a portfolio-grade fintech platform that demonstrates three production-critical concerns working together:

- transactional integrity with ACID semantics, optimistic locking and distributed locking
- immutable auditability through Merkle blocks and deterministic cryptographic verification
- scalable edge handling through a Node.js BFF that protects the core ledger and absorbs read-heavy traffic

## Architecture

- `java-ledger/`
  Core ledger control plane in Java 21 + Spring Boot 3.3. Handles account balance mutation, double-entry transfer posting, optimistic locking, Redis-backed idempotency and post-commit audit publication.
- `dotnet-audit/`
  Audit and security subdomain in .NET 8. Consumes Redis Pub/Sub events, batches them into Merkle blocks, persists block metadata and supports integrity verification.
- `node-bff/`
  Secure edge layer in Node.js 20 + Express. Validates JWTs, caches balance reads in Redis, proxies write operations to the Java core and serves the dashboard UI.
- `infra/postgres/init.sql`
  Idempotent schema bootstrap for ledger tables, audit tables and sample accounts.
- `docker-compose.yml`
  End-to-end local runtime with PostgreSQL 16, Redis 7.2, Redlock participants, service health checks and strict dependency ordering.

## Product Highlights

- double-entry transfer posting with atomic debit and credit
- `@Version` optimistic locking on accounts with explicit retry logging
- Redisson-based distributed account locking using `lock:account:{accountId}`
- Redis idempotency cache with 7-day retention for transfer replay protection
- post-commit transaction publication to Redis Pub/Sub
- in-memory Merkle tree batching every 100 transactions or 60 seconds
- recent transaction and audit block read models for operator visibility
- polished control-room dashboard served directly by the BFF

## Running Locally

1. Copy `.env.example` to `.env`.
2. Start Docker Desktop or another compatible Docker daemon.
3. Run `docker compose up --build`.
4. Open `http://localhost:3000`.

## Test and Validation

- Node syntax: `node --check node-bff/server.js`
- Node tests: `cd node-bff && npm test`
- .NET build: `dotnet build dotnet-audit/dotnet-audit.csproj`
- .NET tests: `dotnet test dotnet-audit.Tests/dotnet-audit.Tests.csproj`
- Concurrency harness: `node scripts/concurrency-test.js`

## Demo Workflow

- use the dashboard to inspect accounts, execute credit/debit/transfer commands and review the most recent operations
- verify recent Merkle blocks from the audit panel
- run the concurrency script to simulate 100 simultaneous debits against a single account and inspect retry logs from `java-ledger`
