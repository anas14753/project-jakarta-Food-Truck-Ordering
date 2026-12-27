# Production Checklist — Food Truck Ordering

Checked on 2026-12-20 on branch `step-11-audit-readme`; staff password rotation
tested and HTTPS/`Secure`/`SameSite` procedure documented on 2026-12-26 on branch
`step-12-evidence`.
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
| 5 | Session cookies are `HttpOnly`; `Secure` is set when served over HTTPS. | **NOT DONE** | `HttpOnly` is **done** (`web.xml` `<http-only>true</http-only>`, `COOKIE` tracking; live `Set-Cookie: JSESSIONID=...; path=/foodtruck; HttpOnly`). However the delivered demo is served over plain HTTP (`http://localhost:8080/foodtruck`), so the live cookie has **no `Secure` and no `SameSite`** attribute. This item remains **NOT DONE** for the delivered app: no production TLS certificate is configured and the flags are not enabled/verified. Exact steps to serve over HTTPS and enable `Secure` + `SameSite=Lax` are in section 6. Do **not** set `<secure>true</secure>` while the app is still served over plain HTTP, because browsers will not send the session cookie back and staff login will break. |
| 6 | Logout invalidates the session on the server. | **DONE** | `LogoutServlet.doPost` calls `session.invalidate()`; `GET /logout` returns 405 and does not log out. `LogoutServletTest` (3 tests) passes, and `docs/security-results.txt` records `PASS CSRF-05 GET /logout without token | HTTP 405`. |
| 7 | BCrypt cost is at least 10. | **DONE** | `PasswordHasher.COST = 12` (`src/main/java/com/foodtruck/service/PasswordHasher.java`), above the minimum of 10; `PasswordHasherTest` passes. Seeded hashes in PostgreSQL are `$2a$12$` and 60 characters long (`docs/production-results.txt` section 3). |
| 8 | Error pages do not expose stack traces. | **DONE** | `web.xml` maps 400/401/403/404/405/500 and `Throwable` to `/error`; `ErrorServlet` returns fixed generic HTML or JSON and logs exception details only to the server log; `error.jsp` is `session="false"`. `ErrorServletTest` (5 tests) and `ApiExceptionMapperTest` pass. `docs/security-results.txt`: `ERR-01` to `ERR-05` PASS (including malformed JSON, invalid id, wrong method, no stack traces). |
| 9 | Default test accounts are documented and disabled or changed for production. | **DONE** | The demo accounts are documented in `README.md` (`chef` / `kitchen123`, `admin` / `admin123`) and `db/prod/seed.sql` creates them from BCrypt cost 12 hashes so the assessment demo works. The documented **production password-change procedure in section 3, step 7 was tested on 2026-12-26** against Docker PostgreSQL 16.4 with the prod WildFly deployment: a temporary BCrypt `$2a$12$` 60-character hash was generated (temporary password not saved or committed), applied with the `psql` SQL template (`BEGIN / UPDATE 1 / COMMIT`), and verified: the old password was rejected with HTTP 200 and the generic `Invalid username or password.` message, while the new password logged in (HTTP 302 to `/kitchen`, `/kitchen` HTTP 200); the seeded demo hash was then restored and the demo login worked again. No real password or production hash is committed. Before any real deployment, run section 3, step 7 for `chef` and `admin` (or remove/replace the demo rows); never expose the documented demo passwords on a public server. |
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

### 7. Rotate a production staff password (tested 2026-12-26)

The application checks passwords with `service.PasswordHasher`, which uses
BCrypt cost 12: every stored value is a 60-character hash beginning `$2a$12$`.
Never put a real password or production hash in the repository,
`db/prod/seed.sql`, git history or shared shell history. The procedure below
generates a hash on the operator machine and passes it to `psql` as a variable;
the SQL template uses `:'new_hash'` so psql applies safe literal quoting.

**a. Generate a BCrypt cost 12 hash (JDK 17+ `jshell` + jbcrypt 0.4):**

```powershell
$env:FT_NEW_PW = 'REPLACE_WITH_A_NEW_STRONG_PASSWORD'   # never commit; clear afterwards
$jshell = "$env:JAVA_HOME\bin\jshell.exe"
$jbcrypt = "$env:USERPROFILE\.m2\repository\org\mindrot\jbcrypt\0.4\jbcrypt-0.4.jar"
# If the jar is missing: mvn dependency:get "-Dartifact=org.mindrot:jbcrypt:0.4" "-Dtransitive=false"
@'
import org.mindrot.jbcrypt.BCrypt;
System.out.println(BCrypt.hashpw(System.getenv("FT_NEW_PW"), BCrypt.gensalt(12)));
/exit
'@ | & $jshell --class-path $jbcrypt -q
Remove-Item Env:FT_NEW_PW
```

Copy the single 60-character output line beginning with `$2a$12$` (it contains
only letters, digits, `.`, `/` and `$`). In bash, export the password variable,
run the same `jshell` snippet with
`--class-path "$HOME/.m2/repository/org/mindrot/jbcrypt/0.4/jbcrypt-0.4.jar" -q`,
then `unset FT_NEW_PW`.

**b. Apply the SQL template to the production PostgreSQL database:**

Template to save outside the repository (for example `$env:TEMP\update-password.sql`):

```sql
BEGIN;
UPDATE users
SET password_hash = :'new_hash'
WHERE username = :'username';
COMMIT;
```

PowerShell (from the repository root with `.env` loaded as in section 3.1):

```powershell
@'
BEGIN;
UPDATE users
SET password_hash = :'new_hash'
WHERE username = :'username';
COMMIT;
'@ | Set-Content -LiteralPath "$env:TEMP\update-password.sql" -Encoding ascii

# Use single quotes in PowerShell so $2a$12$... is not expanded as a variable.
$newHash = '$2a$12$REPLACE_WITH_THE_GENERATED_60_CHAR_HASH'
$staffUser = 'chef'   # or 'admin'
Get-Content -Raw "$env:TEMP\update-password.sql" | docker compose exec -T postgres psql -v ON_ERROR_STOP=1 -U $env:POSTGRES_USER -d $env:POSTGRES_DB -v "username=$staffUser" -v "new_hash=$newHash"
# Expected output: BEGIN, UPDATE 1, COMMIT
```

Bash equivalent (single quotes protect the `$` characters):

```bash
docker compose exec -T postgres psql -v ON_ERROR_STOP=1 \
  -U "$POSTGRES_USER" -d "$POSTGRES_DB" \
  -v username=chef \
  -v new_hash='$2a$12$REPLACE_WITH_THE_GENERATED_60_CHAR_HASH' \
  < "$HOME/update-password.sql"
```

Check the stored value without printing the whole hash:

```powershell
docker compose exec -T postgres psql -U $env:POSTGRES_USER -d $env:POSTGRES_DB -c "SELECT username, left(password_hash, 7) AS prefix, length(password_hash) AS hash_len FROM users ORDER BY id;"
# Expected: prefix '$2a$12$' and hash_len 60 for every account.
```

**c. Verify and clean up:**

Use a fresh browser or private window and try to log in at
`http://localhost:8080/foodtruck/login`:
- The old password must fail with the generic `Invalid username or password.`
  message (HTTP 200 login page, no redirect).
- The new password must succeed: HTTP 302 to `/foodtruck/kitchen` (or `/admin`
  for `admin`), and the page must return HTTP 200.
- Remove temporary files and variables (`Remove-Item Env:FT_NEW_PW`, delete the
  temporary SQL file) and never commit the generated hash or password. Existing
  logged-in sessions remain valid until logout or server restart; invalidate
  staff sessions after a password change.

**Tested evidence (2026-12-26, Docker PostgreSQL 16.4 + WildFly 41.0.1.Final prod deployment):**
- Baseline `chef` / `kitchen123` login -> HTTP 302 `/foodtruck/kitchen`; `/kitchen` HTTP 200.
- Generated a temporary hash for a random temporary password (not saved in the repository): prefix `$2a$12$`, length 60.
- Ran the SQL template with `docker compose exec -T postgres psql ...`: `BEGIN`, `UPDATE 1`, `COMMIT`; database check showed `$2a$12$ len=60`.
- Old password after the update -> HTTP 200 login page containing `<p class="message error" role="alert">Invalid username or password.</p>` (no redirect to `/kitchen`).
- New password after the update -> HTTP 302 `/foodtruck/kitchen`; `/kitchen` HTTP 200.
- Restored the seeded demo hash with the same SQL template -> `chef` / `kitchen123` login HTTP 302 and `/kitchen` HTTP 200 again. The temporary password variable was removed; no password or production hash was committed.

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

The following were open on 2026-12-20. Items 1, 3, 4 and 5 still block calling
this production-ready; items 2 and 6 are now done:

1. **NOT DONE:** HTTPS/TLS in production, `Secure` and `SameSite` session cookies. The demo runs over plain HTTP and the delivered cookie is only `HttpOnly`; exact steps are in section 6.
2. **DONE (2026-12-26):** changing the documented demo accounts in production. The tested BCrypt hash + SQL procedure is in section 3, step 7; the assessment seed still creates the demo accounts on purpose, so run section 3, step 7 for `chef` and `admin` before any real deployment.
3. **NOT DONE:** failed-login/security audit logging and log shipping/retention.
4. **NOT DONE:** a least-privilege database role instead of the container superuser.
5. **NOT DONE:** scheduled encrypted backups, restore drills and monitoring (manual backup/restore is documented and tested in section 4).
6. **DONE:** the submission documentation exists: `README.md` (dev and production steps, per-test-class sentences), `docs/api.md` and `docs/api.http`, `docs/erd.md`, `docs/security.md` (one-page summary) with `docs/security-details.md` (full details), `docs/sql-log.txt`, and `AI_USAGE.md` (reviewed by the student in their own words).

## 6. HTTPS, `Secure` and `SameSite` cookies (NOT DONE - exact procedure)

**Current status: NOT DONE and not verified in the delivered app.** The demo is
documented and tested over plain HTTP at `http://localhost:8080/foodtruck`
(WildFly bound to `127.0.0.1`). `src/main/webapp/WEB-INF/web.xml` sets only
`<http-only>true</http-only>` and `<tracking-mode>COOKIE</tracking-mode>`, and the
live response is:

```text
Set-Cookie: JSESSIONID=...; path=/foodtruck; HttpOnly
```

There is no `Secure` and no `SameSite` attribute. WildFly 41's default
`standalone.xml` also contains a self-signed localhost `https` listener on port
8443 (not a production certificate), but the delivered application does not set
the cookie flags and is not verified as an HTTPS production deployment. Do not
mark this item DONE until the steps below are applied and the response header
has been checked over HTTPS.

**Step 1 - serve the application over HTTPS with a trusted certificate.**

For a local test, WildFly's default self-signed `https` listener on 8443 is
enough (`https://localhost:8443/foodtruck`; the browser will warn about the
self-signed certificate). For production, create a PKCS12 keystore with the
CA-signed certificate and private key (or terminate TLS at a reverse proxy
instead). Example commands on Windows:

```powershell
# Create a keystore (replace CN and CHANGE_ME; never commit the keystore/passwords).
& "$env:JAVA_HOME\bin\keytool.exe" -genkeypair -alias foodtruck -keyalg RSA -keysize 2048 -validity 365 `
  -dname "CN=foodtruck.example.com" `
  -keystore "C:\wildfly-41\standalone\configuration\foodtruck.keystore" `
  -storetype PKCS12 -storepass CHANGE_ME -keypass CHANGE_ME

# In jboss-cli.bat --connect:
/subsystem=elytron/key-store=foodtruckKS:add(path="foodtruck.keystore", relative-to="jboss.server.config.dir", type=PKCS12, credential-reference={clear-text="CHANGE_ME"})
/subsystem=elytron/key-manager=foodtruckKM:add(key-store=foodtruckKS, algorithm="SunX509", credential-reference={clear-text="CHANGE_ME"})
/subsystem=elytron/server-ssl-context=foodtruckSSL:add(key-manager=foodtruckKM)
# Point the default HTTPS listener at the new SSL context.
/subsystem=undertow/server=default-server/https-listener=https:write-attribute(name=ssl-context, value=foodtruckSSL)
# If your standalone.xml has no https-listener, add one instead:
# /subsystem=undertow/server=default-server/https-listener=https:add(socket-binding=https, ssl-context=foodtruckSSL)
:reload
```

Bind WildFly to the interface your users/proxy connect to (or put it behind a
TLS reverse proxy), and either serve only HTTPS or redirect HTTP to HTTPS before
staff login. Use a credential store instead of `clear-text` in a real server.

**Step 2 - set the `Secure` cookie flag in `web.xml`.**

Edit `src/main/webapp/WEB-INF/web.xml` (this is a source change, so rebuild and
redeploy the WAR after it):

```xml
<session-config>
    <cookie-config>
        <http-only>true</http-only>
        <secure>true</secure>
    </cookie-config>
    <tracking-mode>COOKIE</tracking-mode>
</session-config>
```

Then rebuild and deploy:

```powershell
mvn clean package
Copy-Item target\foodtruck.war C:\wildfly-41\standalone\deployments\foodtruck.war -Force
```

Do **not** set `<secure>true</secure>` while the app is still used over plain
HTTP: browsers will not send a `Secure` cookie over HTTP and staff login will
fail. If HTTPS is terminated at a reverse proxy, configure the proxy to add the
flag instead (for example nginx `proxy_cookie_flags ~ secure;`), or keep the
WildFly connector as HTTPS.

**Step 3 - set `SameSite=Lax` with WildFly's Undertow expression filter.**

WildFly 41 ships Undertow's `samesite-cookie` expression filter; no application
code change is needed. Run these interactive commands in `jboss-cli.bat --connect`
(or `jboss-cli.sh --connect`), waiting for the reload in between:

```text
# Define the filter, then reload so its service is installed.
/subsystem=undertow/configuration=filter/expression-filter=foodtruck-samesite:add(expression="samesite-cookie(mode=Lax)")
:reload

# Wait for WildFly to be ready, reconnect jboss-cli, then attach it to the default host.
/subsystem=undertow/server=default-server/host=default-host/filter-ref=foodtruck-samesite:add()
:reload
```

The reload after defining the expression filter is required; adding the host
`filter-ref` before the filter service is installed fails with `WFLYCTL0412`
(missing `org.wildfly.undertow.filter.foodtruck-samesite`). Choose `Strict`
instead of `Lax` only if cross-site top-level navigation is not needed. As an
alternative, a TLS reverse proxy can add `SameSite=Lax` and `Secure` to the
cookie (for example nginx `proxy_cookie_flags ~ samesite=lax secure httponly;`).

**Step 4 - verify over HTTPS (only then mark DONE).**

```powershell
curl.exe -skS -D - -o NUL https://localhost:8443/foodtruck/login | Select-String -Pattern "Set-Cookie"
# Expected: Set-Cookie: JSESSIONID=...; path=/foodtruck; HttpOnly; Secure; SameSite=Lax
```

Also verify in a browser that login over HTTPS works (cookie sent) and that
plain HTTP either redirects to HTTPS or cannot log in. Until those headers and
the HTTPS-only login are actually observed, this checklist item stays
**NOT DONE** and the demo remains HTTP-only.
