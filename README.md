# AURA PRIVÉ — Bespoke Private Event & Concierge Management Platform

Aura Privé is a privacy-first private concierge and event curation platform. The system orchestrates zero-exposure royal galas, heritage palace buyouts, and closed-door diplomatic summits with strict confidentiality, dynamic polymorphic pricing, QR escrow settlement, and role-isolated access control.

The application is built on a Core Java backend, utilizing JDBC (`db.properties`) for relational MariaDB persistence, Java Servlets, Filters, REST/JSON Telemetry, and JSPs for web execution, and an OKLCH glassmorphism UI.

---

## 1. Project Team (B.Tech CSE — Semester 3)

| Name                  | Role                         |
| :-------------------- | :--------------------------- |
| **Bicky Kumar**       | Project Lead                 |
| **Lalan Kumar Dev**   | Lead Developer (`01Dev-hub`) |
| **Mohit Agarwal**     | Team Member                  |
| **Kanhaiya Kushwaha** | Team Member                  |

---

## 2. Application Preview

### Bespoke Client Portal

![Landing Page](docs/landing.png)

### Restricted Concierge Terminal & Database Engine

![Concierge Dashboard](docs/dashboard.png)

### Live Database Verification via JDBC

![Database Check](docs/database_check.png)

---

## 3. Review 2 Innovation & Extra Effort Highlights

1. **Zero-Trust Blind Vendor Fulfillment:** Syndicate vendors accept and deploy logistics for engagements while client identities remain redacted (`Redacted (Client #ID)`), preventing VIP identity leaks.
2. **Sovereign QR Escrow & Printable Royal Access Pass:** Generates dynamic payment QR codes (with automatic local SVG QR fallback when offline), records verified wire/UTR references in `event_payments`, and issues printable access passes (`PASS-AP-XXX`).
3. **Dual-Mode Persistence & Failover Engine:** Operates seamlessly against live **MariaDB** via externalized `db.properties` and automatically fails over to a thread-safe, disk-persisted store (`data/users_store.properties`) when run offline.
4. **Offline Sovereign Vault Trivia:** Automatically detects dropped internet connectivity and launches a factual luxury hospitality and heritage palace trivia overlay, alongside a subtle bottom-right launcher for live demos.
5. **Live REST/JSON Telemetry Endpoint (`/api/telemetry`):** Exposes real-time active engagement counts, settled voucher metrics, and thread-pool dispatch statistics.
6. **Containerized & Cloud-Ready Blueprints:** Includes `Dockerfile`, `docker-compose.yml`, and `render.yaml` for reproducible deployment.

---

## 4. Technical Architecture & Core Concepts

### Model-View-Controller (MVC) & Role-Based Security

- **Model:** Encapsulates business logic, domain entities (`Event`, `GalaEvent`, `SummitEvent`), type-safe enumerations (`EventType`, `SecurityClearance`, `VendorStatus`, `PaymentStatus`), and split server-side payload validation (`validatePayload()` and `validateNewBooking()`).
- **View:** Responsive JSPs (`index.jsp`, `login.jsp`, `dashboard.jsp`, `sanctuaries.jsp`, `logistics.jsp`, `telemetry.jsp`) with XSS output sanitization (`Event.escapeHtml()`) and an OKLCH 24K gold and obsidian glassmorphism theme.
- **Controller & Security Filter:** `EventServlet.java`, `AuthServlet.java`, `TelemetryApiServlet.java`, and `AuthFilter.java` (`@WebFilter({"/events", "/dashboard.jsp"})`) enforce role-isolated HTTP sessions (`ADMIN`, `CLIENT`, `VENDOR`), handle persistent account registration, and coordinate full CRUD and escrow operations.

### Object-Oriented Design (OOP)

- **Interfaces (`SecuredEntity.java`):** Defines formal clearance contracts enforcing verification across high-profile entities.
- **Inheritance & Abstract Classes (`Event.java`):** Root abstraction encapsulating core event attributes, date validation (`LocalDate`), security clearance allow-lists, and escrow voucher state.
- **Polymorphism (`GalaEvent.java`, `SummitEvent.java`):** Specialized subclasses overriding `calculateBaseLogisticsFee()` to dynamically compute custom pricing based on event architecture, VIP volume, and zero-airspace surcharges.
- **Type-Safe Enumerations:** `EventType`, `SecurityClearance`, `VendorStatus`, and `PaymentStatus` replace raw string comparisons with compile-time constants.
- **Exception Handling (`ExclusiveAccessException.java`):** Custom checked domain exception thrown and caught across `Event`, `EventDAO`, `VIPRegistry.register()`, `AuthServlet`, and `EventServlet`.

### Collections, Generics & Concurrency

- **Generic Registry (`VIPRegistry<T SecuredEntity extends>`):** Enforces compile-time type safety over Java Collections (`List<T>`) and validates entities upon registration.
- **Thread-Safe Simulator & Multithreading (`DiscreetNotificationService.java`):** Uses `Executors.newFixedThreadPool(3)` for non-blocking background dispatches with `AtomicInteger` tracking, alongside `CopyOnWriteArrayList`, `ConcurrentHashMap`, and `AtomicInteger` ID sequences in `EventDAO`.

### Data Access Layer (JDBC & DAO)

- **Externalized Config & Singleton Connection (`DBConfig.java`, `DatabaseConnection.java`):** Reads JDBC URL, credentials, and driver settings from local `db.properties` with environment variable overrides (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`).
- **Data Access Object (`EventDAO.java`):** Encapsulates full CRUD logic (`INSERT`, `SELECT ... LEFT JOIN clients`, `UPDATE`, `DELETE`), escrow ledger entries (`event_payments`), encrypted concierge notes (`concierge_messages`), and persistent user authentication (`users`).

---

## 5. Directory Architecture

```text
AuraPrive-EventManagement/
│
├── database/
│   ├── schema.sql                               # Relational MariaDB DDL schema (6 tables)
│   ├── seed_data.sql                            # Initial Indian palace, client, vendor & voucher records
│   └── javapro.sql                              # Master SQL entry script
├── docs/
│   ├── account_create.png                       # Unified login & account creation gate preview
│   ├── client_view.png                          # Private client sanctuary & live telemetry preview
│   ├── dashboard.png                            # Concierge terminal preview
│   ├── database_check.png                       # Terminal JDBC database verification view
│   ├── landing.png                              # Client-facing bespoke landing portal preview
│   ├── terminal_run_test.png                    # Standalone CLI rubric verifier output
│   └── vendor_view.png                          # Syndicate vendor logistics dispatch preview
│
├── lib/
│   └── mysql-connector-j-8.3.0.jar              # MySQL/MariaDB JDBC connector library
│
├── src/
│   └── main/
│       ├── java/
│       │   └── com/auraprive/
│       │       ├── dao/
│       │       │   ├── DBConfig.java            # Externalized db.properties & env loader
│       │       │   ├── DatabaseConnection.java  # Thread-safe JDBC Singleton connection manager
│       │       │   └── EventDAO.java            # Full CRUD, JOINs, Escrow & persistent user store
│       │       ├── exception/
│       │       │   └── ExclusiveAccessException.java # Custom security exception wrapper
│       │       ├── model/
│       │       │   ├── SecuredEntity.java       # Access contract interface
│       │       │   ├── Event.java               # Abstract base entity & split payload validators
│       │       │   ├── GalaEvent.java           # Polymorphic implementation subclass 1
│       │       │   ├── SummitEvent.java         # Polymorphic implementation subclass 2
│       │       │   ├── VIPRegistry.java         # Type-safe bounded Generic collection
│       │       │   ├── EventType.java           # Enum: GALA, SUMMIT
│       │       │   ├── SecurityClearance.java   # Enum: approved security protocols
│       │       │   ├── VendorStatus.java        # Enum: vendor fulfillment states
│       │       │   └── PaymentStatus.java       # Enum: escrow & royal pass states
│       │       ├── service/
│       │       │   └── DiscreetNotificationService.java # ExecutorService thread-pool worker
│       │       ├── servlet/
│       │       │   ├── AuthFilter.java          # @WebFilter protecting /events & /dashboard.jsp
│       │       │   ├── AuthServlet.java         # Multi-role login, signup & password controller
│       │       │   ├── EventServlet.java        # Role-isolated CRUD, Escrow & Notes controller
│       │       │   └── TelemetryApiServlet.java # Live JSON telemetry endpoint (/api/telemetry)
│       │       ├── StandaloneWebRunner.java     # Embedded HTTP server with 30-min session cookies
│       │       ├── SystemVerification.java      # 5-test rubric verifier & interactive CLI menu
│       │       └── UnitTestSuite.java           # 10-point automated unit & security test suite
│       │
│       └── webapp/
│           ├── css/
│           │   └── luxury-style.css             # OKLCH Glassmorphism responsive UI
│           ├── js/
│           │   └── app.js                       # Offline Sovereign Vault Trivia & UI enhancements
│           ├── index.jsp                        # Client-facing bespoke entry portal
│           ├── login.jsp                        # Role-based login, sign-up & password change gate
│           ├── dashboard.jsp                    # Role-isolated dashboard, QR Escrow & Royal Pass UI
│           ├── sanctuaries.jsp                  # Pillar 01: Heritage palace enclaves & date-lock check
│           ├── logistics.jsp                    # Pillar 02: Polymorphic logistics & escrow calculator
│           ├── telemetry.jsp                    # Pillar 03: Zero-trust telemetry & privacy vault
│           └── WEB-INF/
│               └── web.xml                      # Deployment descriptor
│
├── .gitignore                                   # Excludes compiled bytecode, data/ & local db.properties
├── Dockerfile                                   # Container image definition
├── docker-compose.yml                           # Multi-container JVM + MariaDB stack
├── render.yaml                                  # Free-tier cloud deployment blueprint
├── run-verification.bat                         # One-click compiler, test runner & web launcher
└── README.md                                    # Architectural specification & execution guide
```

---

## 6. Requirements, Setup & How to Run

### Prerequisites

- **Java Development Kit (JDK):** Version 11, 17, or 21+
- **Database (Optional):** MariaDB or MySQL Server on port `3306`. _(If MariaDB/MySQL is not running, the application automatically runs in **Thread-Safe Offline Simulator Mode** with disk-backed user persistence in `data/users_store.properties`)._

### One-Click Launch (Windows)

1. Extract or clone the `AuraPrive-EventManagement` folder.
2. Double-click **`run-verification.bat`** (or run `.\run-verification.bat` in PowerShell).
3. The script compiles all source files into `out/`, runs the **10 automated assertions in `UnitTestSuite`**, executes the **5 integration checks in `SystemVerification`**, opens **`http://localhost:8080/login.jsp`** in your browser, and starts the interactive terminal console.

### Default Evaluator Test Accounts (Passcode: `123456` for all)

- **Admin / Developer Console:** `admin@pro.abc` (Full CRUD & multi-table administration across Events, Clients, Vendors, and Escrow Ledger)
- **Client Portal:** `client@pro.abc` (Isolated private bookings, QR Escrow payment settlement, and Royal Access Pass vouchers)
- **Vendor Portal:** `ven@pro.abc` (Accept, deploy, or decline engagements with redacted client identities)

### Real MariaDB / MySQL Database Setup

1. Load the split schema and seed records:
   ```powershell
   Get-Content database/schema.sql, database/seed_data.sql | mysql -u root -p
   ```
2. Set your password via a local `db.properties` file (`db.password=your_password`) or environment variable before launching `run-verification.bat`:
   ```powershell
   $env:DB_PASSWORD="your_mysql_root_password"
   .\run-verification.bat
   ```

### Deploying to Apache Tomcat 9

1. Compile the classes including the Servlets and Filter against Tomcat's `servlet-api.jar`:
   ```powershell
   javac -encoding UTF-8 -d src/main/webapp/WEB-INF/classes -cp "lib/mysql-connector-j-8.3.0.jar;$env:CATALINA_HOME/lib/servlet-api.jar;src/main/java" src/main/java/com/auraprive/exception/*.java src/main/java/com/auraprive/model/*.java src/main/java/com/auraprive/service/*.java src/main/java/com/auraprive/dao/*.java src/main/java/com/auraprive/servlet/*.java
   ```
2. Copy `lib/mysql-connector-j-8.3.0.jar` into `src/main/webapp/WEB-INF/lib/` and deploy `src/main/webapp` to `$CATALINA_HOME/webapps/auraprive`.

### Containerized Launch (Docker Compose)

```bash
docker-compose up --build
```

---

## 7. Scope & Enterprise Roadmap

- **Connection Pooling:** `DatabaseConnection` maintains a single thread-safe shared JDBC `Connection` instance to stay dependency-free; high-concurrency production deployments can replace it with `HikariCP`.
- **Adaptive Password Hashing:** Account passcodes are hashed using standard `SHA-256` (`MessageDigest`) and persisted across both MariaDB (`users`) and local disk (`data/users_store.properties`); enterprise deployments can upgrade to salted `Argon2` or `BCrypt`.
