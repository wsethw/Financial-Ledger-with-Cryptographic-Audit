# Atlas Ledger

![Java](https://img.shields.io/badge/Java-21-red)
![.NET](https://img.shields.io/badge/.NET-8-purple)
![Node.js](https://img.shields.io/badge/Node.js-20-green)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-blue)
![Redis](https://img.shields.io/badge/Redis-7.2-red)
![Docker](https://img.shields.io/badge/Docker-Ready-blue)
![License](https://img.shields.io/badge/License-MIT-yellow)

Atlas Ledger is a **portfolio-grade fintech platform** demonstrating three production-critical concerns working together:

- **Transactional integrity** with ACID semantics, optimistic locking, and distributed locking
- **Immutable auditability** through Merkle blocks and deterministic cryptographic verification
- **Scalable edge handling** via a Node.js BFF that protects the core ledger and absorbs read-heavy traffic

---

## System Architecture
<img width="3004" height="2602" alt="deepseek_mermaid_20260423_aeda74" src="https://github.com/user-attachments/assets/681d9037-ac9b-43c6-a825-aaa3b8bd6588" />

```mermaid
graph TD
    User[User / Browser] -->|HTTPS| BFF[Node.js BFF]
    BFF -->|JWT validation| BFF
    BFF -->|Write: transfers| Java[Java Ledger]
    BFF -->|Read: balances| RedisCache[(Redis Cache)]
    Java -->|Persist| PG[(PostgreSQL)]
    Java -->|Publish event via Redis Pub/Sub| RedisBroker[(Redis Broker)]
    RedisBroker -->|Consume| DotNet[.NET Audit]
    DotNet -->|Build Merkle blocks| PG
    DotNet -->|Verify integrity| PG
    BFF -->|Serve static files| Dashboard[Control Room Dashboard]
```

All services communicate asynchronously where appropriate, ensuring the core ledger remains responsive and audit trails immutable.

---

## Project Structure

```
.
├── java-ledger/                 # Core ledger (Java + Spring Boot)
├── dotnet-audit/                # Audit & Merkle tree (C# .NET 8)
├── node-bff/                    # Edge layer + dashboard (Node.js + Express)
├── infra/
│   └── postgres/init.sql        # Idempotent schema bootstrap
├── scripts/
│   └── concurrency-test.js      # Concurrency simulation harness
├── docker-compose.yml
└── .env.example
```

---

## Services Breakdown

| Service | Technology | Responsibility |
|---------|------------|----------------|
| Java Ledger | Java 21 + Spring Boot 3.3 | Core ledger: account balances, double-entry transfers, optimistic locking, Redis-backed idempotency, post-commit audit publication |
| .NET Audit | .NET 8 | Consumes Redis Pub/Sub events, batches transactions into Merkle blocks, persists block metadata, supports integrity verification |
| Node.js BFF | Node.js 20 + Express | Secure edge layer: validates JWTs, caches balance reads in Redis, proxies writes to Java core, serves dashboard UI |
| PostgreSQL | 16 | Persistent storage for ledger tables, audit tables, and sample accounts |
| Redis | 7.2 | Message broker (Pub/Sub), idempotency cache, distributed locking (Redlock), balance cache for BFF |

---

## Product Highlights

- Double-entry transfer posting with atomic debit and credit
- `@Version` optimistic locking on accounts with explicit retry logging
- Redisson-based distributed account locking (`lock:account:{accountId}`)
- Redis idempotency cache (7-day TTL) for transfer replay protection
- Post-commit transaction publication to Redis Pub/Sub
- In-memory Merkle tree batching: every 100 transactions or 60 seconds
- Recent transaction and audit block read models for operator visibility
- Control-room dashboard (static HTML/CSS/JS served by BFF)
- Concurrency test harness to validate locking and idempotency

---

## API Examples

The Node.js BFF exposes the following endpoints to the frontend dashboard and may be called programmatically.

### Health Check

```http
GET /health
```

Response:

```json
{ "status": "ok" }
```

### Get Account Balance

```http
GET /api/accounts/:accountId/balance
```

Response:

```json
{
  "accountId": "acc-1",
  "balance": 1250.00
}
```

### Credit an Account (Single Entry)

```http
POST /api/accounts/:accountId/credit
```

Request body:

```json
{
  "amount": 100.00,
  "idempotencyKey": "credit-unique-123"
}
```

Response (200 OK):

```json
{
  "transactionId": "tx-550e8400-e29b-41d4-a716-446655440000",
  "newBalance": 1350.00
}
```

### Debit an Account (Single Entry)

```http
POST /api/accounts/:accountId/debit
```

Request body:

```json
{
  "amount": 50.00,
  "idempotencyKey": "debit-unique-123"
}
```

### Transfer Between Accounts (Double-Entry)

```http
POST /api/transfers
```

Request body:

```json
{
  "fromAccountId": "acc-1",
  "toAccountId": "acc-2",
  "amount": 75.00,
  "idempotencyKey": "transfer-unique-456"
}
```

Response (200 OK):

```json
{
  "transferId": "tr-550e8400-e29b-41d4-a716-446655440001",
  "status": "COMPLETED"
}
```

### Error Responses

```json
// 409 Conflict (duplicate idempotency key)
{
  "error": "Duplicate request",
  "existingTransactionId": "tx-550e8400-e29b-41d4-a716-446655440000"
}

// 422 Unprocessable Entity (insufficient funds)
{
  "error": "Insufficient funds",
  "accountId": "acc-1",
  "currentBalance": 100.00,
  "requestedAmount": 150.00
}

// 429 Too Many Requests (BFF rate limiting)
{
  "error": "Rate limit exceeded",
  "retryAfter": 30
}

// 401 Unauthorized (invalid or missing JWT)
{
  "error": "Unauthorized"
}
```

---

## Running Locally

### Prerequisites

- Docker Desktop (or a compatible Docker daemon)
- Node.js 20+ (required only for running tests locally)
- .NET 8 SDK (required only for building or running tests locally)

### Steps

1. **Clone the repository**

   ```bash
   git clone https://github.com/your-username/atlas-ledger.git
   cd atlas-ledger
   ```

2. **Set up environment variables**

   ```bash
   cp .env.example .env
   ```

   Edit `.env` if necessary (default values work for local development).

3. **Start the entire system**

   ```bash
   docker compose up --build
   ```

   This command starts PostgreSQL, Redis (with multiple instances for Redlock), the Java ledger, the .NET audit service, and the Node.js BFF with proper dependency ordering and health checks.

4. **Access the control-room dashboard**

   Open [http://localhost:3000](http://localhost:3000) in a web browser.

---

## Test and Validation

### Syntax Check (Node.js BFF)

```bash
node --check node-bff/server.js
```

### Node.js BFF Unit Tests

```bash
cd node-bff
npm install
npm test
```

### .NET Audit Service Build

```bash
dotnet build dotnet-audit/dotnet-audit.csproj
```

### .NET Audit Service Tests

```bash
dotnet test dotnet-audit.Tests/dotnet-audit.Tests.csproj
```

### Concurrency Harness

```bash
node scripts/concurrency-test.js
```

This script simulates 100 or more concurrent operations against a single account to validate optimistic locking, distributed locking, and idempotency.

---

## Demo Workflow

1. Open the dashboard at `http://localhost:3000`
2. Inspect sample accounts – initial balances are preloaded from `init.sql`
3. Execute commands:
   - Credit an account (add funds)
   - Debit an account (subtract funds)
   - Transfer between accounts (atomic debit + credit)
4. Review recent operations – the dashboard displays recent transactions
5. Verify Merkle blocks – navigate to the audit panel to view recent Merkle blocks and their root hashes
6. Run the concurrency script – observe retry logs in the `java-ledger` console and verify data consistency

---

## Current Limitations

Atlas Ledger is a **portfolio-grade demonstration** and is not intended for production use without further development. Known limitations include:

- **Simplified authentication** – JWT validation is implemented, but no JWT issuance endpoint is provided. OAuth2 or SSO integration is absent.
- **No real banking integration** – all transactions are simulated; there is no connection to payment gateways or bank APIs.
- **BFF scalability** – the Node.js BFF does not support horizontal scaling with session affinity (no sticky sessions or shared session store).
- **Manual concurrency tests** – not integrated into a continuous integration pipeline.
- **No CI/CD pipeline** – builds and deployments are manual.
- **No dead letter queue (DLQ)** – failed audit events are logged but not automatically retried.
- **Limited observability** – there is no centralized logging, metrics collection (e.g., Prometheus), or distributed tracing (e.g., OpenTelemetry).

---

## Future Enhancements

The following improvements are planned for subsequent iterations:

- CI/CD pipeline (GitHub Actions) with automated testing and Docker image publishing
- OAuth2 / OpenID Connect integration (e.g., Auth0, Keycloak)
- Real payment gateway stubs (Stripe, Adyen) for demonstration purposes
- Dead Letter Queue (DLQ) for failed audit events
- Horizontal scaling for the BFF (Redis session store, sticky sessions)
- Observability stack: Prometheus + Grafana, Loki, Tempo
- OpenAPI/Swagger documentation for all public APIs
- Kubernetes deployment manifests (Helm charts)
- End-to-end integration tests using Testcontainers

---

## License

This project is licensed under the MIT License. See the [LICENSE](LICENSE) file for details.

---

## Purpose

This project was developed as a **portfolio-grade system** to demonstrate:

- Distributed systems design with multiple runtimes (Java, .NET, Node.js)
- Financial integrity patterns (idempotency, locking, double-entry accounting)
- Cryptographic audit trails (Merkle trees for immutability)
- Scalable edge architecture (BFF pattern with caching)
- Real-world production concerns beyond basic CRUD operations

**Ready to explore?** Run `docker compose up --build` and open `http://localhost:3000`. Contributions and feedback are welcome.

Este README agora possui um tom corporativo, direto e profissional, adequado para ambientes formais ou para apresentação a recrutadores e avaliadores técnicos mais conservadores.
