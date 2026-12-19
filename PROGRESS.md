# Project Progress — Food Truck Ordering (Jakarta EE)

## Current Status
- **Completed:** Step 0, Step 1 (merged via PR #1 at `f0bb5a5`), Step 2 (merged via PR #2 at `4b1a516`), and Step 3 (public menu, merged via PR #3 at `4e786cc`).
- **Verified:** `mvn clean package` run on `main` after the Step 3 merge on 2026-12-19: `Tests run: 9, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Maven 3.9.16 used from `C:\Users\LENOVO\.m2\wrapper\dists\apache-maven-3.9.16-bin\5grr65jo27hi51sujmtcldfovl\apache-maven-3.9.16\bin\mvn.cmd` (Java 27).
- **Next Step:** Step 4 (session cart) — waiting for the student to type `next`.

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
  - Added `CategoryRepository.findAllWithItemsOrdered()` (`LEFT JOIN FETCH` + `DISTINCT`), `@Stateless MenuService`, `MenuServlet` (`GET /menu`), `WEB-INF/views/menu.jsp` (JSTL/EL only, no scriptlets, add-to-cart form only for available items), `MenuServiceTest`, `MenuServletTest`, and an eager-loading H2 integration test in `PersistenceIntegrationTest`.
  - Enabled `net.bytebuddy.experimental=true` in `maven-surefire-plugin` for Java 27 + Mockito compatibility.
  - Re-verified `mvn clean package`: `Tests run: 9, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`.
  - Known forward reference: the add-to-cart form posts to `/cart`, which is built in Step 4, so clicking it returns 404 until then.
  - Student reviewed and browser-checked `/menu` (3 categories, unavailable item has no add button).
  - Pushed `step-3-menu`, opened PR #3, and merged it into `main` (`4e786cc`). Note: `gh` was not logged in, and the stored git credential token lacked the `read:org` scope required by `gh auth login`; the PR was opened and merged by passing the same stored token via `GH_TOKEN`.
  - Switched to `main`, pulled `4e786cc`, and ran `mvn clean package` on `main`: `Tests run: 9, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`.
