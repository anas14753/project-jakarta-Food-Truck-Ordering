# Project Progress — Food Truck Ordering (Jakarta EE)

## Current Status
- **Completed:** Step 0, Step 1 (merged via PR #1 at `f0bb5a5`), Step 2 (merged via PR #2 at `4b1a516`), and Step 3 (public menu) on branch `step-3-menu`.
- **Next Step:** Step 4 (session cart) — waiting for student review, merge, and `next`.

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
  - Created branch `step-2-entities`, added entities (`User`, `Category`, `MenuItem`, `Order` with `@Version`, `OrderItem` snapshot), enums (`Role`, `OrderStatus`), repositories, `import.sql`, and `PersistenceIntegrationTest`, merged via PR #2 into `main` (`4b1a516`).
- **Step 3 (public menu):**
  - Pulled `main` (`4b1a516`) and created branch `step-3-menu`.
  - Added `CategoryRepository.findAllWithItemsOrdered()` (`JOIN FETCH`), `@Stateless MenuService`, `MenuServlet` (`GET /menu`), `WEB-INF/views/menu.jsp` (JSTL/EL only, no scriptlets, add-to-cart form only for available items), `MenuServiceTest`, `MenuServletTest`, and an eager-loading H2 integration test in `PersistenceIntegrationTest`.
  - Enabled `net.bytebuddy.experimental=true` in `maven-surefire-plugin` for Java 27 + Mockito compatibility.
  - Verified `mvn clean package`: `Tests run: 9, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`.
  - WildFly browser check of `/menu` not run locally (WildFly installation not present on disk).
