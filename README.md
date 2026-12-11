# AURA PRIVÉ — Bespoke Private Event & Concierge Management Platform

Aura Privé is a privacy-first private concierge and event curation platform. The system orchestrates zero-exposure royal galas, heritage palace buyouts, and closed-door diplomatic summits with strict confidentiality, dynamic polymorphic pricing, QR escrow settlement, and role-isolated access control.

The application is built on a Core Java backend using JDBC (`db.properties`) for relational MariaDB persistence, Java Servlets, Filters, REST/JSON Telemetry, and JSPs for web execution, an automated **JUnit 5 (30-test)** verification suite, and a responsive OKLCH glassmorphism UI.

---

## 1. Project Team (B.Tech CSE — Semester 3)

| Name                  | Role                                    | Key Responsibilities                                              |
| :-------------------- | :-------------------------------------- | :---------------------------------------------------------------- |
| **Bicky Kumar**       | Team Leader                             | Team coordination, review scheduling & milestone tracking         |
| **Lalan Kumar Dev**   | Lead Full-Stack Architect (`01Dev-hub`) | Primary dev (Java/Servlet/UI), MariaDB, JUnit 5 QA & presentation |
| **Kanhaiya Kushwaha** | Database & Documentation Support        | SQL verification queries, repo documentation & UI screenshots     |
| **Mohit Agarwal**     | Manual QA Tester                        | Manual UI flow testing & edge-case validation                     |

---

## 2. Application Preview

### Bespoke Landing Portal & Role Sign-Up

![Landing Page](docs/landing.png)

![Account Creation & Role Gate](docs/account_create.png)

### Restricted Concierge Terminal, Client Portal & Vendor View

![Concierge Dashboard](docs/dashboard.png)

![Client Sanctuary Portal](docs/client_view.png)

![Syndicate Vendor Fulfillment View](docs/vendor_view.png)

### Security Guards, JUnit 5 Tests & Live MariaDB Verification

![Past-Date Booking Guard](docs/client_past_date_guard.png)

![Automated Test Execution](docs/terminal_run_test.png)

![Live Database Check](docs/database_check.png)

![Live Database Verification Detail](docs/database_check2.png)

![JaCoCo Coverage Report](docs/jacoco_coverage.png)

> _Note: CLI and standalone HTTP runner classes (`StandaloneWebRunner`, `StandaloneHtmlRenderer`, and `SystemVerification`) are excluded from JaCoCo coverage in `pom.xml` so metrics reflect core domain, DAO, security, and servlet logic._

---

## 3. Review 2 Innovation & Extra Effort Highlights

1. **Zero-Trust Blind Vendor Fulfillment:** Syndicate vendors accept and deploy logistics for engagements while client identities remain redacted (`Redacted (Client #ID)`), preventing VIP identity leaks.
2. **Sovereign QR Escrow & Printable Royal Access Pass:** Generates dynamic payment QR codes (with automatic local SVG QR fallback when offline), records verified wire/UTR references in `event_payments`, and issues printable access passes (`PASS-AP-XXX-YYY`).
3. **PBKDF2WithHmacSHA256 Authentication & Dual-Mode Persistence:** Derives 256-bit password keys with `PBKDF2WithHmacSHA256` (120,000 iterations, per-user 16-byte `SecureRandom` salts) and constant-time verification (`MessageDigest.isEqual`) inside a dedicated `UserDAO`, with automatic legacy-hash migration and disk-backed failover (`data/users_store.properties`) when MariaDB is offline.
4. **Offline Sovereign Vault Trivia:** Automatically detects dropped internet connectivity and launches a factual luxury hospitality and heritage palace trivia overlay, alongside a bottom-right launcher for live demos.
5. **Live REST/JSON Telemetry Endpoint (`/api/telemetry`):** Exposes real-time active engagement counts, settled voucher metrics, projected escrow volume, and thread-pool dispatch statistics without exposing patron PII.
6. **Containerized & Cloud-Ready Blueprints:** Includes `Dockerfile`, `docker-compose.yml`, and `render.yaml` for reproducible deployment.

---

## 4. Technical Architecture & Core Concepts

### Model-View-Controller (MVC) & Role-Based Security

- **Model:** Encapsulates domain entities (`Event`, `GalaEvent`, `SummitEvent`), type-safe enumerations (`EventType`, `SecurityClearance`, `VendorStatus`, `PaymentStatus`), and split server-side payload validation (`validatePayload()` and `validateNewBooking()`).
- **View:** Responsive JSPs (`index.jsp`, `login.jsp`, `dashboard.jsp`, `sanctuaries.jsp`, `logistics.jsp`, `telemetry.jsp`) with XSS output sanitization (`Event.escapeHtml()`), viewport meta tags, `@media` breakpoints, and `StandaloneHtmlRenderer` for embedded HTTP mode.
- **Controller & Security Filter:** `EventServlet.java`, `AuthServlet.java`, `TelemetryApiServlet.java`, and `AuthFilter.java` (`@WebFilter({"/events", "/dashboard.jsp"})`) enforce role-isolated HTTP sessions (`ADMIN`, `CLIENT`, `VENDOR`), session-fixation rotation on login, and full CRUD/escrow workflows.

### Object-Oriented Design (OOP)

- **Interfaces (`SecuredEntity.java`):** Defines formal clearance contracts enforcing verification across high-profile entities.
- **Inheritance & Abstract Classes (`Event.java`):** Root abstraction encapsulating shared attributes, ISO date validation (`LocalDate`), guest capacity bounds (`1–500`), security clearance allow-lists, and escrow voucher state.
- **Polymorphism (`GalaEvent.java`, `SummitEvent.java`):** Subclasses overriding `calculateBaseLogisticsFee()` to dynamically compute fees (`$25k + $1.5k/guest` for Galas; `$40k + $2.2k/guest` plus a `$15k` zero-airspace surcharge under `Maximum Discretion` for Summits).
- **Type-Safe Enumerations:** `EventType`, `SecurityClearance`, `VendorStatus`, and `PaymentStatus` replace raw string comparisons with compile-time constants.
- **Exception Handling (`ExclusiveAccessException.java`):** Custom checked domain exception (`serialVersionUID = 1L`) enforcing clearance contracts, date locking, and input validation across every layer.

### Collections, Generics & Concurrency

- **Generic Registry (`VIPRegistry<T extends SecuredEntity>`):** Enforces compile-time type safety over Java Collections (`List<T>`) and validates entities upon registration.
- **Concurrency (`DiscreetNotificationService.java` & DAOs):** Uses `Executors.newFixedThreadPool(3)` for non-blocking background dispatches with `AtomicInteger` tracking, alongside `CopyOnWriteArrayList`, `ConcurrentHashMap`, and synchronized check-then-act locks in `EventDAO` and `UserDAO`.

### Modular Data Access Layer (JDBC & DAO)

- **Externalized Config & Singleton Connection (`DBConfig.java`, `DatabaseConnection.java`):** Reads JDBC URL, credentials, driver, and configurable demo passcode (`demo.passcode` / `AURAPRIVE_DEMO_PASSCODE`) from local `db.properties` with environment variable overrides.
- **Separated DAOs (`EventDAO.java` & `UserDAO.java`):** `EventDAO` handles engagement CRUD (`LEFT JOIN clients`), single-client venue locking, escrow settlement (`event_payments`), and concierge dispatches (`concierge_messages`), while `UserDAO` isolates identity management, `PBKDF2WithHmacSHA256` key derivation, and login lockouts.

### Automated JUnit 5 Verification (`src/test/java`)

- **30 Isolated JUnit 5 (`@Test`) Assertions** executed via `junit-platform-console-standalone-1.10.2.jar` or `mvn test` (with JaCoCo coverage reporting at **75%+** across core backend/servlet classes) using dynamic `LocalDate.now()` dates, live MariaDB verification (`[TEST ENV] DB mode: MySQL 12.3.2-MariaDB`), and `@AfterEach` teardown cleanup:
- `DomainAndSecurityTest` (14 tests): Polymorphic fees, airspace surcharges, past-date and capacity boundaries, `VIPRegistry<T>`, enums, XSS escaping, `DBConfig`, `PBKDF2WithHmacSHA256` uniqueness and verification, user registration/password rotation, 5-attempt login lockout, duplicate/short-password rejection, `ADMIN` self-signup block, and async notification dispatch.
- `EventAndEscrowDAOTest` (8 tests): Double-booking prevention, escrow settlement + Royal Pass voucher issuance + ledger verification, blank/short reference rejection, single-vendor exclusivity locking, protocol/note updates, cascade-safe cancellation, and multi-threaded `CountDownLatch` concurrency tests for venue-date and vendor locks.
- `ServletAndFilterTest` (8 tests): `AuthFilter` blocking/allowing sessions, `AuthServlet` invalid login/session-fixation rotation/logout, `EventServlet` client isolation/admin directories/vendor restrictions/create+delete lifecycle, and `TelemetryApiServlet` JSON contract.

---

## 5. Directory Architecture

```text
AuraPrive-EventManagement/
│
├── database/
│   ├── schema.sql                               # Relational MariaDB DDL schema (6 tables)
│   ├── seed_data.sql                            # Initial Indian palace, client, vendor & PBKDF2 seed records
│   ├── verification_queries.sql                 # Multi-table JOIN & escrow revenue audit queries
│   └── javapro.sql                              # Master SQL entry script
├── docs/
│   ├── account_create.png                       # Unified login & account creation gate preview
│   ├── client_past_date_guard.png               # Past-date validation guard preview
│   ├── client_view.png                          # Private client sanctuary & escrow preview
│   ├── dashboard.png                            # Concierge terminal preview
│   ├── database_check.png                       # Live JDBC database verification output
│   ├── database_check2.png                      # Multi-table relational query verification
│   ├── jacoco_coverage.png                      # JaCoCo instruction & branch coverage report
│   ├── landing.png                              # Client-facing bespoke landing portal preview
│   ├── terminal_run_test.png                    # Automated JUnit 5 & verification suite output
│   └── vendor_view.png                          # Syndicate vendor blind-redaction preview
│
├── lib/
│   ├── junit-platform-console-standalone-1.10.2.jar # JUnit 5 Jupiter test engine & console runner
│   ├── mysql-connector-j-8.3.0.jar              # MySQL/MariaDB JDBC connector library
│   └── servlet-api.jar                          # Java Servlet 4.0 API for compilation & testing
│
├── src/
│   ├── main/
│   │   ├── java/com/auraprive/
│   │   │   ├── dao/
│   │   │   │   ├── DBConfig.java                # Externalized db.properties & env config loader
│   │   │   │   ├── DatabaseConnection.java      # Thread-safe JDBC Singleton connection manager
│   │   │   │   ├── EventDAO.java                # Engagement CRUD, JOINs, Escrow & Notes DAO
│   │   │   │   └── UserDAO.java                 # PBKDF2WithHmacSHA256 auth, lockout & user store DAO
│   │   │   ├── exception/
│   │   │   │   └── ExclusiveAccessException.java # Custom checked security & validation exception
│   │   │   ├── model/
│   │   │   │   ├── SecuredEntity.java           # Access contract interface
│   │   │   │   ├── Event.java                   # Abstract base entity & split payload validators
│   │   │   │   ├── GalaEvent.java               # Polymorphic subclass 1
│   │   │   │   ├── SummitEvent.java             # Polymorphic subclass 2
│   │   │   │   ├── VIPRegistry.java             # Type-safe bounded Generic collection
│   │   │   │   ├── EventType.java               # Enum: GALA, SUMMIT
│   │   │   │   ├── SecurityClearance.java       # Enum: approved security protocols
│   │   │   │   ├── VendorStatus.java            # Enum: vendor fulfillment states
│   │   │   │   └── PaymentStatus.java           # Enum: escrow & royal pass states
│   │   │   ├── service/
│   │   │   │   └── DiscreetNotificationService.java # ExecutorService thread-pool worker
│   │   │   ├── servlet/
│   │   │   │   ├── AuthFilter.java              # @WebFilter protecting /events & /dashboard.jsp
│   │   │   │   ├── AuthServlet.java             # Multi-role login, signup & password controller
│   │   │   │   ├── EventServlet.java            # Role-isolated CRUD, Escrow & Notes controller
│   │   │   │   └── TelemetryApiServlet.java     # Live JSON telemetry endpoint (/api/telemetry)
│   │   │   ├── StandaloneHtmlRenderer.java      # Presentation renderer for embedded HTTP mode
│   │   │   ├── StandaloneWebRunner.java         # Embedded HTTP server with session & cookie guards
│   │   │   └── SystemVerification.java          # 5-step rubric verifier & interactive CLI menu
│   │   │
│   │   └── webapp/
│   │       ├── css/luxury-style.css             # OKLCH Glassmorphism responsive UI (@media rules)
│   │       ├── js/app.js                        # Offline Sovereign Vault Trivia & UI enhancements
│   │       ├── index.jsp                        # Client-facing bespoke entry portal
│   │       ├── login.jsp                        # Role-based login, sign-up & password change gate
│   │       ├── dashboard.jsp                    # Role-isolated dashboard, QR Escrow & Royal Pass UI
│   │       ├── sanctuaries.jsp                  # Pillar 01: Heritage palace enclaves & date-lock check
│   │       ├── logistics.jsp                    # Pillar 02: Polymorphic logistics & escrow calculator
│   │       ├── telemetry.jsp                    # Pillar 03: Zero-trust telemetry & privacy vault
│   │       └── WEB-INF/web.xml                  # Deployment descriptor & session cookie config
│   │
│   └── test/java/com/auraprive/
│       ├── DomainAndSecurityTest.java           # JUnit 5: OOP, bounds, generics, XSS & PBKDF2 auth
│       ├── EventAndEscrowDAOTest.java           # JUnit 5: DAO date locks, escrow & concurrency tests
│       └── servlet/ServletAndFilterTest.java    # JUnit 5: AuthFilter, Auth/Event/Telemetry Servlets
│
├── .gitignore                                   # Excludes bytecode, data/, zips & local db.properties
├── db.properties.example                        # Safe configuration template for evaluators
├── Dockerfile                                   # Container image definition
├── docker-compose.yml                           # Multi-container JVM + MariaDB stack
├── pom.xml                                      # Optional Maven + JaCoCo build & coverage config
├── render.yaml                                  # Free-tier cloud deployment blueprint
├── run-verification.bat                         # Compiles all packages, runs JUnit 5 & launches portal
└── README.md                                    # Architectural specification & execution guide
```

## 6. Requirements, Setup & How to Run

### Prerequisites

- **Java Development Kit (JDK):** Version 11, 17, or 21+
- **Database (Optional):** MariaDB or MySQL Server on port `3306`. _(If MariaDB/MySQL is offline, the application automatically runs in **Thread-Safe Offline Simulator Mode** with disk-backed user persistence in `data/users_store.properties`)._

### One-Click Build, JUnit 5 Test & Launch (Windows)

1. Extract or clone the `AuraPrive-EventManagement` folder.
2. Copy `db.properties.example` to `db.properties` and set your local MariaDB password _(or leave blank for Offline Mode)_.
3. Run **`.\run-verification.bat`** (or double-click it).
4. The script compiles **all production sources including `servlet/`**, compiles and executes all **30 JUnit 5 tests**, runs the **5 integration checks in `SystemVerification`**, opens **`http://localhost:8080/login.jsp`**, and exposes **`http://localhost:8080/api/telemetry`**.

### Default Evaluator Test Accounts (Demo-Only Passcode: `123456`)

> **Demo-Only Default:** `123456` is provided solely for local evaluation convenience and can be overridden at runtime via the `AURAPRIVE_DEMO_PASSCODE` environment variable or `demo.passcode` in `db.properties`.

- **Admin / Developer Console:** `admin@pro.abc` (Full CRUD & multi-table oversight across Events, Clients, Vendors, and Escrow Ledger)
- **Client Portal:** `client@pro.abc` (Isolated private bookings, QR Escrow payment settlement, and Royal Access Pass vouchers)
- **Vendor Portal:** `ven@pro.abc` (Accept, deploy, or decline engagements with redacted client identities)

### Optional Maven & JaCoCo Coverage Run

````powershell
mvn test
### Live MariaDB / MySQL Database Setup

```powershell
Get-Content database/schema.sql, database/seed_data.sql | mysql -u root -p
````

### Deploying to Apache Tomcat 9

1. Compile production classes directly into `WEB-INF/classes`:
   ```powershell
   javac -encoding UTF-8 -d src/main/webapp/WEB-INF/classes -cp "lib/mysql-connector-j-8.3.0.jar;lib/servlet-api.jar;src/main/java" src/main/java/com/auraprive/exception/*.java src/main/java/com/auraprive/model/*.java src/main/java/com/auraprive/service/*.java src/main/java/com/auraprive/dao/*.java src/main/java/com/auraprive/servlet/*.java
   ```
2. Copy `lib/mysql-connector-j-8.3.0.jar` into `src/main/webapp/WEB-INF/lib/` and deploy `src/main/webapp` to `$CATALINA_HOME/webapps/auraprive`.

### Containerized Launch (Docker Compose)

```bash
docker-compose up --build
```

---

## 7. Scope & Enterprise Roadmap

- **Connection Pooling:** `DatabaseConnection` maintains a thread-safe shared JDBC `Connection` instance to stay lightweight without external build managers; high-concurrency production deployments can swap in `HikariCP`.
- **Key Derivation Hardening:** Passcodes use `PBKDF2WithHmacSHA256` (120,000 iterations, 16-byte `SecureRandom` salt, 256-bit derived key) with constant-time verification (`MessageDigest.isEqual`) and transparent legacy-hash upgrades; enterprise deployments with external dependencies can optionally swap in memory-hard `Argon2id`.

---

## 8. Review 1 vs. Review 2 Progression

| Feature Area               | Review 1 Baseline                    | Review 2 Upgrade                                                                                                                                                                          |
| :------------------------- | :----------------------------------- | :---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Testing & QA**           | 5-step console check only            | **30 automated JUnit 5 (`@Test`) assertions** (including multi-threaded concurrency & lockout tests) + optional Maven/ JaCoCo coverage (**75%** core)                                     |
| **Security & Auth**        | In-memory users / plain hash         | Dedicated `UserDAO` with **`PBKDF2WithHmacSHA256` (120k iterations)**, 5-attempt (2-min) login lockout, `SameSite=Strict` / `AURA_SESSION_ID` cookies, `java.util.logging` & `AuthFilter` |
| **Payments & Billing**     | Fee calculation only                 | Interactive QR/Wire Escrow modal (offline SVG fallback), `event_payments` ledger & printable Royal Access Pass                                                                            |
| **Type Safety**            | Raw status strings                   | 4 compile-time Java `enum`s (`EventType`, `SecurityClearance`, `VendorStatus`, `PaymentStatus`)                                                                                           |
| **Architecture & SQL**     | Single SQL file & monolithic classes | Split `UserDAO` + `StandaloneHtmlRenderer`, externalized `db.properties`, and modular `schema.sql`, `seed_data.sql` & `verification_queries.sql`                                          |
| **Responsive UI & Extras** | Desktop CSS only                     | Mobile `@media` breakpoints, viewport meta tags, `/api/telemetry` JSON endpoint, Offline Vault Trivia & Docker/Render blueprints                                                          |
