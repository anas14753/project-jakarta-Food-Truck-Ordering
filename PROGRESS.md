# Project Progress — Food Truck Ordering (Jakarta EE)

## Current Status
- **Completed:** Step 1 (skeleton) on branch `step-1-skeleton` (awaiting manual WildFly deployment / HTTP 200 verification)
- **Next Step:** Step 2 (entities and seed data) — waiting for student to verify WildFly deployment (if needed) and type `next`.

## Step History
- **Step 0 (check and design):**
  - Checked installed tool versions (Java 27, Git 2.47.0, IntelliJ bundled Maven 3.9.16; `mvn` missing from PATH and WildFly folder needs to be restored/verified).
  - Read `AGENTS.md` and `Project_Assignments_2026.pdf`; documented conflicts (BCrypt vs PBKDF2, `@Singleton` requirement, PostgreSQL production profile + `PRODUCTION_CHECKLIST.md`, extra docs, AI policy Section 9).
  - Created `docs/design-note.md` with all 7 required parts; reviewed by student.
  - Initialized Git repository on `main`, added `.gitignore`, and committed Step 0 (`step 0: design note`).
- **Step 1 (skeleton):**
  - Created branch `step-1-skeleton` from `main`.
  - Added `pom.xml` (Jakarta EE 11 API in `provided` scope, JUnit 5/Mockito/H2 in `test` scope, `dev` H2 and `prod` PostgreSQL profiles with resource filtering), `package-info.java` markers (`entity`, `repository`, `service`, `api`), `HomeServlet`, `persistence.xml`, `beans.xml`, `web.xml`, `WEB-INF/views/home.jsp` (JSTL/EL, no scriptlets), and `HomeServletTest`.
  - Ran `mvn clean package`: `Tests run: 1, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`, produced `target/foodtruck.war`.
  - WildFly deployment / HTTP 200 check not run locally (WildFly installation not present on disk); manual deployment commands provided.
