# Project Progress — Food Truck Ordering (Jakarta EE)

## Current Status
- **Completed:** Step 0, Step 1 (merged via PR #1 at `f0bb5a5`), and Step 2 (entities, repositories, `import.sql`, and H2 integration tests) on branch `step-2-entities`.
- **Next Step:** Step 3 (public menu) — waiting for student review, merge, and `next`.

## Step History
- **Step 0 (check and design):**
  - Checked installed tool versions (Java 27, Git 2.47.0, IntelliJ bundled Maven 3.9.16; `mvn` missing from PATH and WildFly folder needs to be restored/verified).
  - Read `AGENTS.md` and `Project_Assignments_2026.pdf`; documented conflicts (BCrypt vs PBKDF2, `@Singleton` requirement, PostgreSQL production profile + `PRODUCTION_CHECKLIST.md`, extra docs, AI policy Section 9).
  - Created `docs/design-note.md` with all 7 required parts; reviewed by student.
  - Initialized Git repository on `main`, added `.gitignore`, and committed Step 0 (`step 0: design note`).
- **Step 1 (skeleton):**
  - Created branch `step-1-skeleton`, built Maven WAR skeleton (`pom.xml`, `persistence.xml`, `beans.xml`, `web.xml`, `HomeServlet`, `WEB-INF/views/home.jsp`, `HomeServletTest`), merged via PR #1 into `main` (`f0bb5a5`).
  - Verified `mvn clean package` on `main`: `Tests run: 1, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`.
- **Step 2 (entities and seed data):**
  - Created branch `step-2-entities` from `main`.
  - Added entities & enums (`Role`, `OrderStatus`, `User`, `Category`, `MenuItem`, `Order` with `@Version`, `OrderItem` snapshot copy of `itemName`/`unitPrice`), repositories (`UserRepository`, `CategoryRepository`, `MenuItemRepository`, `OrderRepository`) using named-parameter JPQL only, `src/main/resources/import.sql` (3 categories, 8 menu items including 1 unavailable, identity restarted at 100), and test-only H2/Hibernate 7.4/Yasson integration test setup (`PersistenceIntegrationTest`).
  - Verified `mvn clean package`: `Tests run: 6, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Verified `target/foodtruck.war` contains no test-only JARs.
  - WildFly deployment test not run locally (WildFly installation not present on disk).
