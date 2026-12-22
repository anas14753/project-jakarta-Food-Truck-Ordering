# Production Checklist — Food Truck Ordering

Checked on 2026-12-20 on branch `step-11-audit-readme`.
Target verified: WildFly 41.0.1.Final on Windows, PostgreSQL 16.4 in Docker
(`postgres:16.4-alpine`), PostgreSQL JDBC driver 42.7.4.

The status is either **DONE** or **NOT DONE**; reasons and exact evidence are
given for every item. Full command output from the production run is saved in
`docs/production-results.txt`.

## 1. PDF minimum contents

| # | Requirement (assignment Section 8) | Status | Evidence and notes |
|---|-------------------------------------|--------|--------------------|
| 1 | Credentials are read from the environment or the server, not from source. | **DONE** | `docker-compose.yml` reads `POSTGRES_DB`, `POSTGRES_USER` and `POSTGRES_PASSWORD` from the environment/`.env`; no credentials are hard-coded. `.env` is ignored by Git (`git check-ignore -v .env` -> `.gitignore:37`); `.env.example` contains placeholders only. `deploy/wildfly-postgres.cli` reads `DB_URL`, `DB_USER`, `DB_PASSWORD` and `POSTGRES_JDBC_JAR` with `${env.*}` and is run with `--resolve-parameter-values`. The local generated password was searched in tracked files with `git grep -F` and not found. WildFly stores the datasource in its server configuration outside the repository; for stricter production use an Elytron credential store/vault instead of the plain datasource password attribute. |
| 2 | The production persistence unit uses PostgreSQL, not H2. | **DONE** | `pom.xml` profile `prod` sets `db.jndi=java:jboss/datasources/FoodTruckPostgresDS`; built `target/classes/META-INF/persistence.xml` has that JTA datasource. Clean-run server log shows `Database JDBC URL [jdbc:postgresql://127.0.0.1:5432/foodtruck]`, `PostgreSQL JDBC Driver` and `PostgreSQLDialect`. |
| 3 | `hbm2ddl.auto` is `validate` or the schema is managed by migrations. | **DONE** | `pom.xml` profile `prod` sets `hibernate.hbm2ddl.auto=validate` (not `update`). `db/prod/schema.sql` creates the five tables and indexes; `db/prod/seed.sql` loads data. The prod WAR started without schema errors (Hibernate validation passed). |
| 4 | The WAR was deployed to a clean server and the main flow was exercised. | **DONE** | WildFly `standalone.xml` was restored to pristine configuration (only `ExampleDS`), the `org.postgresql` module was absent, and `data/`, `tmp/`, `deployments/` and `log/` were cleared. After the CLI script, `WFLYSRV0010: Deployed "foodtruck.war"` appeared; `/menu` returned 200 with 3 categories; `POST /api/orders` returned 201 for `P-0001`; `/api/orders/P-0001` and `/orders/status?number=P-0001` returned 200; `chef` login returned 302 to `/kitchen` and `/kitchen` returned 200 showing the order. PostgreSQL contained the order row. 0 `ERROR`/`Exception` lines in `server.log`. |
| 5 | Session cookies are `HttpOnly`; `Secure` is set when served over HTTPS. | **NOT DONE** | `HttpOnly` is **done** (`web.xml` `<http-only>true</http-only>`, `COOKIE` tracking; live `Set-Cookie: JSESSIONID=...; path=/foodtruck; HttpOnly`). However the app is served over plain HTTP (`http://localhost:8080/foodtruck`) and no HTTPS connector/TLS certificate is configured, so `Secure` is not set and `SameSite` is not set either. Before real production: enable HTTPS (WildFly TLS or a TLS reverse proxy), set the session cookie `secure=true`, and add `SameSite=Lax`/`Strict` (for example at the proxy, since `web.xml` has no SameSite element). |
| 6 | Logout invalidates the session on the server. | **DONE** | `LogoutServlet.doPost` calls `session.invalidate()`; `GET /logout` returns 405 and does not log out. `LogoutServletTest` (3 tests) passes, and `docs/security-results.txt` records `PASS CSRF-05 GET /logout without token | HTTP 405`. |
| 7 | BCrypt cost is at least 10. | **DONE** | `PasswordHasher.COST = 12` (`src/main/java/com/foodtruck/service/PasswordHasher.java`), above the minimum of 10; `PasswordHasherTest` passes. Seeded hashes in PostgreSQL are `$2a$12$` and 60 characters long (`docs/production-results.txt` section 3). |
| 8 | Error pages do not expose stack traces. | **DONE** | `web.xml` maps 400/401/403/404/405/500 and `Throwable` to `/error`; `ErrorServlet` returns fixed generic HTML or JSON and logs exception details only to the server log; `error.jsp` is `session="false"`. `ErrorServletTest` (5 tests) and `ApiExceptionMapperTest` pass. `docs/security-results.txt`: `ERR-01` to `ERR-05` PASS (including malformed JSON, invalid id, wrong method, no stack traces). |
| 9 | Default test accounts are documented and disabled or changed for production. | **NOT DONE** | The demo accounts are documented in `README.md` (`chef` / `kitchen123`, `admin` / `admin123`), and `db/prod/seed.sql` creates both accounts from BCrypt hashes so the assessment demo works. They are **not disabled or changed** for production. Before real deployment, replace both password hashes (or remove the demo rows) and use real accounts; never use the documented demo passwords on a public server. |
| 10 | Database backup and restore steps are written down. | **DONE** | Commands are in section 4 below. Tested: `pg_dump` exited 0 and produced a 10,648-byte dump; restoring it into a scratch database (`foodtruck_restore_test`) exited 0 and returned the `P-0001` order; the scratch database and temporary files were removed. Note: backups are manual; no scheduled backup job is configured. |

## 2. Additional production checks

| Area | Status | Evidence and notes |
|------|--------|--------------------|
| PostgreSQL exposed only on the host loopback | **DONE** | `docker-compose.yml` publishes `127.0.0.1:5432:5432` only; `docker ps` shows `127.0.0.1:5432->5432/tcp`. |
| PostgreSQL pinned and persistent | **DONE** | Image pinned to `postgres:16.4-alpine`; named volume `foodtruck_pgdata` (Docker volume `projectjeejakarta_foodtruck_pgdata`); healthcheck uses `pg_isready`. |
| JDBC driver and datasource registered by script | **DONE** | `deploy/wildfly-postgres.cli` installed `org.postgresql` (`module.xml` + `postgresql-42.7.4.jar`), registered driver `postgresql`, created `FoodTruckPostgresDS`; `test-connection-in-pool` returned `[true]`. Driver jar source: Maven Central `org.postgresql:postgresql:42.7.4` (see section 3). |
| Authorization and CSRF protection | **DONE** | Central `AuthFilter` protects `/kitchen`, `/admin` and protected API paths; CSRF tokens on state-changing requests; `docs/security-results.txt` final run: **35 passed, 0 failed** (AUTH, CSRF, session fixation, SQLi, XSS, error-page and brute-force checks). |
| Application/server logging | **DONE** | WildFly writes `server.log`; prod startup logs driver, datasource, JPA and deployment lines (section 5 of `docs/production-results.txt`); `ErrorServlet` logs exception details server-side; `OrderReadyNotifier` logs one READY notification per order; `show_sql=false` in production. WildFly's default rotating file handler handles rotation. |
| Security audit logging of failed logins | **NOT DONE** | `LoginServlet` and `LoginAttemptService` throttle after 5 failures and return 429, but they do not write failed-login/lockout events to the server log. Add a `Logger` entry (username/IP, never password) and log shipping/retention before production. |
| HTTPS / TLS | **NOT DONE** | No HTTPS listener or certificate is configured; the verified deployment is HTTP on loopback only (`127.0.0.1:8080`). Configure an HTTPS connector or TLS reverse proxy and then enable `Secure` + `SameSite` cookies. |
| Database least privilege | **NOT DONE** | The local Docker database uses `POSTGRES_USER` (the container superuser) as the application user and table owner. For production create a separate migration owner and a restricted application role with only needed DML privileges, and point the WildFly datasource at that role. |
| Automated backups / monitoring | **NOT DONE** | Manual backup/restore is documented and tested. Add a scheduled encrypted backup job, retention, restore drills and monitoring/alerting for production. |
| Production documentation set | **DONE** | All documents now exist in the repository: `README.md` (dev and production steps, per-test-class sentences), `docs/api.md` and `docs/api.http`, `docs/erd.md`, `docs/security.md` (one-page summary) with `docs/security-details.md` (full details), and `AI_USAGE.md` (reviewed by the student, 20 rows in their own words). |

## 3. Repeatable production setup steps

These are the steps that were actually run for the verification in
`docs/production-results.txt`.

### Prerequisites

- Docker Desktop running (`docker version`, `docker ps`).
- Maven 3.9.x and JDK 17+ (JDK 25 was used for WildFly).
- A clean WildFly 41 installation (`C:\wildfly-41` here).

### 1. Local environment file (not committed)

```powershell
Copy-Item .env.example .env
# Edit .env and replace every placeholder with local values.
# .env is ignored by Git.
Get-Content .env | ForEach-Object {
  if ($_ -match '^([A-Z_]+)=(.*)$') { Set-Item -Path "Env:$($Matches[1])" -Value $Matches[2] }
}
```

In bash/Git Bash use `set -a; . ./.env; set +a` instead of the PowerShell loader.

### 2. Start PostgreSQL and apply schema + seed

```powershell
docker compose up -d
docker ps --filter name=foodtruck-postgres
Get-Content -Raw db/prod/schema.sql | docker compose exec -T postgres psql -v ON_ERROR_STOP=1 -U $env:POSTGRES_USER -d $env:POSTGRES_DB
Get-Content -Raw db/prod/seed.sql   | docker compose exec -T postgres psql -v ON_ERROR_STOP=1 -U $env:POSTGRES_USER -d $env:POSTGRES_DB
```

Wait for the container health status `healthy` before applying the scripts.

### 3. Get the PostgreSQL JDBC driver jar

Pinned version `42.7.4`:

```powershell
mvn dependency:get "-Dartifact=org.postgresql:postgresql:42.7.4" "-Dtransitive=false"
# Jar: C:\Users\<you>\.m2\repository\org\postgresql\postgresql\42.7.4\postgresql-42.7.4.jar
```

Alternative direct download from Maven Central:

```text
https://repo1.maven.org/maven2/org/postgresql/postgresql/42.7.4/postgresql-42.7.4.jar
```

Set `POSTGRES_JDBC_JAR` in `.env` (or the shell environment) to the jar path.
The CLI script installs it as the WildFly module `org.postgresql`; the jar is
not bundled in the WAR.

### 4. Build the production WAR

```powershell
mvn clean package -Pprod
```

This runs the tests and writes `target/foodtruck.war` with
`java:jboss/datasources/FoodTruckPostgresDS` and `hbm2ddl.auto=validate`.

### 5. Run the jboss-cli script on a clean WildFly

Start WildFly with a pristine `standalone.xml` (no `FoodTruckPostgresDS`, no
`org.postgresql` module), then run:

```powershell
C:\wildfly-41\bin\jboss-cli.bat --connect --resolve-parameter-values --file=deploy/wildfly-postgres.cli
```

`--resolve-parameter-values` is required so jboss-cli expands
`${env.POSTGRES_JDBC_JAR}`, `${env.DB_URL}`, `${env.DB_USER}` and
`${env.DB_PASSWORD}` before sending the commands. Check:

```powershell
C:\wildfly-41\bin\jboss-cli.bat --connect --command='/subsystem=datasources/data-source=FoodTruckPostgresDS:test-connection-in-pool'
# expected: "result" => [true]
```

### 6. Deploy and smoke-test

Copy `target\foodtruck.war` to `C:\wildfly-41\standalone\deployments\`.
Wait for `WFLYSRV0010: Deployed "foodtruck.war"` in `server.log` and confirm no
`ERROR`/`Exception` lines. Then:

```powershell
curl.exe -sS -o NUL -w "%{http_code}`n" http://localhost:8080/foodtruck/menu
curl.exe -sS -X POST http://localhost:8080/foodtruck/api/orders `
  -H "Content-Type: application/json" `
  -d '{"customerName":"Alice","items":[{"itemId":1,"quantity":2},{"itemId":4,"quantity":1}]}'
docker compose exec -T postgres psql -U $env:POSTGRES_USER -d $env:POSTGRES_DB `
  -c "SELECT id, pickup_number, customer_name, status, total_amount, version FROM orders;"
```

Stop the database when finished with `docker compose stop` (the named volume
keeps the data). Restart with `docker compose up -d`.

To return to development: rebuild with `mvn clean package` (default `dev`
profile, H2 `ExampleDS` with `create-drop`). The production datasource must not
be present in a clean dev server configuration; it was removed when the
verification was reversed back to the pristine standalone configuration.

## 4. Backup and restore steps

Run from the repository root with `.env` loaded in bash/Git Bash/WSL
(PowerShell uses `Get-Content -Raw <file> | docker compose exec -T ... psql ...`
because `<` is not a PowerShell redirection operator). Write backups outside the
repository: the dump contains customer names and order data.

```bash
# Backup (logical SQL dump, cleans objects before recreating them)
docker compose exec -T postgres pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" \
  --clean --if-exists > /secure/backups/foodtruck_backup.sql

# Restore into the existing database
docker compose exec -T postgres psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" \
  -d "$POSTGRES_DB" < /secure/backups/foodtruck_backup.sql

# Restore into a clean scratch database for a restore drill
docker compose exec -T postgres psql -U "$POSTGRES_USER" -d postgres \
  -c "CREATE DATABASE foodtruck_restore_test OWNER $POSTGRES_USER;"
docker compose exec -T postgres psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" \
  -d foodtruck_restore_test < /secure/backups/foodtruck_backup.sql
docker compose exec -T postgres psql -U "$POSTGRES_USER" -d foodtruck_restore_test \
  -c "SELECT id, pickup_number, status, total_amount FROM orders;"
docker compose exec -T postgres psql -U "$POSTGRES_USER" -d postgres \
  -c "DROP DATABASE foodtruck_restore_test;"
```

The backup/restore was tested against a scratch database on 2026-12-20; see
`docs/production-results.txt` section 8. No scheduled backup exists yet.

## 5. Open production gaps

The following were open on 2026-12-20; items 1-5 still block calling this production-ready, and item 6 is now done:

1. HTTPS/TLS, `Secure` and `SameSite` session cookies.
2. Changing or disabling the two documented demo accounts in production.
3. Failed-login/security audit logging and log shipping/retention.
4. A least-privilege database role instead of the container superuser.
5. Scheduled encrypted backups, restore drills and monitoring.
6. **DONE:** the submission documentation (item (e)) now exists: `README.md` (dev and production steps, per-test-class sentences), `docs/api.md` and `docs/api.http`, `docs/erd.md`, `docs/security.md` (one-page summary) with `docs/security-details.md` (full details), and `AI_USAGE.md` (reviewed by the student in their own words). This item is closed.
