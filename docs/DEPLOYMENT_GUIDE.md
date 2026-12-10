# RapidResQ — Deployment Guide

## 1. Requirements

- Java 21
- Maven 3.9+
- PostgreSQL 14+ (16 recommended)
- Optional: Docker for local PostgreSQL

## 2. Environment variables

| Variable | Required | Default | Notes |
|---|---|---|---|
| `RRQ_DB_URL` | Yes in production | `jdbc:postgresql://127.0.0.1:5433/rapidresq` | JDBC URL |
| `RRQ_DB_USER` | Yes | `postgres` | Database user |
| `RRQ_DB_PASSWORD` | Yes | `postgres` | Database password |
| `RRQ_ENCRYPTION_KEY` | Yes | empty (ephemeral) | Base64 32-byte AES key |
| `RRQ_DEMO_TOKENS` | No | `true` | Set `false` in production |
| `RRQ_RATE_LIMIT` | No | `true` | Per-address write rate limit |
| `RRQ_RATE_LIMIT_LOGIN` | No | `10` | Sign-in attempts a minute |
| `RRQ_RATE_LIMIT_REGISTER` | No | `5` | Registration attempts a minute |
| `RRQ_RATE_LIMIT_WRITE` | No | `60` | Other writes a minute |
| `PORT` / `--server.port` | No | `8080` | HTTP port |

Generate a key: `openssl rand -base64 32`.

## 3. Create the database

```sql
CREATE DATABASE rapidresq;
CREATE USER rapidresq WITH PASSWORD 'change-me';
GRANT ALL PRIVILEGES ON DATABASE rapidresq TO rapidresq;
ALTER DATABASE rapidresq OWNER TO rapidresq;
```

The app creates all tables through Flyway on first start. Do not create tables by hand.

Local Docker option:

```bash
docker run -d --name rrq-postgres -p 5432:5432 \
  -e POSTGRES_DB=rapidresq -e POSTGRES_USER=rapidresq -e POSTGRES_PASSWORD=change-me \
  postgres:16
```

## 4. Run

```bash
cd DisasterResponseManagementSystem
export RRQ_DB_URL=jdbc:postgresql://127.0.0.1:5432/rapidresq
export RRQ_DB_USER=rapidresq
export RRQ_DB_PASSWORD=change-me
export RRQ_ENCRYPTION_KEY=$(openssl rand -base64 32)
export RRQ_DEMO_TOKENS=false
mvn spring-boot:run
```

Open `http://localhost:8080`. API docs: `/swagger-ui/index.html`,
OpenAPI JSON: `/v3/api-docs`.

### Quick local preview without PostgreSQL

For a temporary preview, run with the H2 test profile. This starts the app with
in-memory data that is cleared on restart; it does not run the automated tests.

```powershell
.\mvn.cmd -Dspring-boot.run.useTestClasspath=true -Dspring-boot.run.profiles=test spring-boot:run
```

Open `http://localhost:8080`. The preloaded demo credentials below are for local
development only.

## 5. Deploy to Render

The repository includes `Dockerfile`, `docker-entrypoint.sh`, and `render.yaml`.
Create a Blueprint from the GitHub branch that contains this project. The
Blueprint generates the admin password and encryption key, turns off demo
accounts and demo tokens, and creates a PostgreSQL database. Find the generated
admin password in the Render service's Environment settings when you sign in.

The included Blueprint uses Render's Free web and Postgres plans in Singapore.
Free web services sleep after 15 minutes without traffic, and Free Postgres
expires 30 days after creation. After its 14-day grace period, its data is deleted.
Use it for a temporary demo only, not for long-lived records or real emergency
operations. This project does not contact 999 or government emergency services.

For a durable deployment, change both plans to paid plans and review Render's
current pricing before syncing the Blueprint.

## 6. Deploy to another JVM host

1. Create a managed PostgreSQL instance and copy its JDBC URL.
2. Set the environment variables above on the web service.
3. Build the jar once: `mvn -DskipTests package`, then deploy
   `target/disaster-response-system-1.0.0.jar` with `java -jar ...`.
4. Use the platform `PORT` variable (`--server.port=$PORT`).
5. Turn off demo tokens. There is no H2 console to disable any more.
6. Keep the encryption key in the platform secret store, not in Git.

HTTPS is required for browser notifications and microphone access.

## 7. Tests

```bash
mvn test
```

- 63 tests pass.
- The Spring suite uses a self-contained H2 database in PostgreSQL mode
  (`src/test/resources/application.properties`), so no database is needed.
- The real PostgreSQL migration test is opt-in:

```bash
RRQ_TEST_DB_URL=jdbc:postgresql://127.0.0.1:5432/rapidresq_test mvn test
```

It cleans `rapidresq_test`, applies `V1__baseline.sql`, validates it and checks
tables and indexes.

## 8. Backup

- Prefer the managed provider's daily snapshots and point-in-time recovery.
- Otherwise schedule `pg_dump -Fc rapidresq > /backups/rapidresq-$(date +%F).dump`.
- Restore with `pg_restore -d rapidresq file.dump`.
- Back up `RRQ_ENCRYPTION_KEY` separately. Losing it makes encrypted donor data
  unreadable.

## 9. Demo note

The seeded users, incidents, teams and shelters are labelled demonstration data.
They are not real emergency records. SOS and escalation features in this project
do not contact real authorities.
