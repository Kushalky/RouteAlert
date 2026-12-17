# RouteAlert – Real-Time Road Disruption & Event Awareness System

> *"One person's report can save hundreds of people from an unexpected road disruption."*

**RouteAlert** is a community-driven Java web application built with **Java 21**, **Vaadin 24**, **Spring Boot**, **MySQL (JDBC + `PreparedStatement`)**, and **Leaflet.js + OpenStreetMap**. It surfaces temporary road closures and local disruptions caused by festivals, religious processions, rallies, public gatherings, accidents, road repairs, and construction before commuters run into unexpected bottlenecks.

---

## 1. Technology Stack

| Layer | Technology |
| :--- | :--- |
| Language | Java 21 |
| Frontend UI | Vaadin 24 (Java-based server-side UI components) |
| Backend Framework | Spring Boot 3.3.5 |
| Map Visualization | Leaflet.js 1.9.4 + OpenStreetMap |
| Database | MySQL 8.0 (`routealert_db`) |
| Data Access | Pure JDBC (`Connection`, `PreparedStatement`, `ResultSet`, JDBC Transactions) |
| Security | BCrypt Password Hashing (`spring-security-crypto`) + Session RBAC |
| Build Tool | Apache Maven |

---

## 2. Project Architecture

```text
com.routealert
├── RouteAlertApplication.java           # Spring Boot + Vaadin AppShell entry point
├── config/
│   ├── AppConfig.java                   # Upload limits, duplicate radius, image static handler
│   ├── DatabaseConfig.java              # MySQL JDBC properties
│   └── DemoDataInitializer.java         # Bootstraps BCrypt hashes & startup expiration sweep
├── enums/                               # UserRole, EventType, ReportStatus, DisruptionLevel, ConfirmationStatus
├── exceptions/                          # InvalidEventException, DuplicateReportException, InvalidLocationException, ...
├── interfaces/                          # Reportable, Verifiable, CrudRepository<T, ID>, RouteSuggestionStrategy
├── model/                               # User (abstract), Contributor, Admin, Event, RoadClosure, Report, ...
├── dao/                                 # DatabaseConnection + 7 JDBC DAO classes
├── service/                             # EventService, ReportService, ConfirmationService, AdminService, Scheduler
├── security/                            # PasswordUtil, SessionManager, AuthService, AccessControlListener
└── ui/
    ├── layout/MainLayout.java           # Shared responsive navbar, notifications, and footer
    ├── components/                      # LeafletMapComponent, EventCard, StatCard, StatusBadge, UiAlerts
    └── views/                           # HomeView, LiveMapView, ExploreEventsView, EventDetailsView,
                                         # ReportEventView, MyContributionsView, AdminDashboardView,
                                         # LoginView, RegisterView, InfoPageView
```

---

## 3. Prerequisites

1. **Java Development Kit (JDK) 21** (e.g., Eclipse Temurin 21 or Oracle JDK 21)
2. **Apache Maven 3.9+** (or use IntelliJ IDEA's bundled Maven)
3. **MySQL Server 8.0+** running locally on port `3306`
4. **IntelliJ IDEA** (recommended IDE)

---

## 4. Database Setup (MySQL)

1. Open **MySQL Workbench** or **MySQL Shell / CLI** and execute the schema & seed script:
   ```sql
   SOURCE database/routealert.sql;
   ```
   Or via terminal:
   ```bash
   mysql -u root -p < database/routealert.sql
   ```
2. Update your MySQL credentials in `src/main/resources/application.properties` if different from `root` / `root`:
   ```properties
   routealert.db.url=jdbc:mysql://localhost:3306/routealert_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
   routealert.db.username=root
   routealert.db.password=YOUR_MYSQL_PASSWORD
   ```

---

## 5. Running the Application Locally

### Option A: Using IntelliJ IDEA
1. Open `RouteAlert` as a Maven project (`File -> Open -> RouteAlert/pom.xml`).
2. Set Project SDK to **Java 21** (`File -> Project Structure -> Project SDK`).
3. Let Maven sync dependencies.
4. Run `com.routealert.RouteAlertApplication`.
5. Open your browser at: **http://localhost:8080**

### Option B: Using Maven CLI
```bash
mvn spring-boot:run
```

---

## 6. Demo Accounts (Seeded by `routealert.sql`)

On first startup, `DemoDataInitializer` converts the seeded marker accounts into salted BCrypt hashes automatically:

| Role | Email | Password |
| :--- | :--- | :--- |
| **Administrator** | `admin@routealert.org` | `Admin@123` |
| **Contributor** | `aarav@routealert.org` | `User@123` |
| **Contributor** | `priya@routealert.org` | `User@123` |

---

## 7. Key Workflows & Testing Checklist

1. **Public Browsing (No Login Required):**
   - Visit `/` (`HomeView`), inspect live KPI counters and recent verified disruptions.
   - Open `/map` (`LiveMapView`), test category filters, lifecycle filters (`Active Now`, `Upcoming`, `Resolved`), location search, and marker popup links.
   - Open `/events` (`ExploreEventsView`) and click **View Details** on any card to inspect `/event/{id}` including alternative route guidance.
2. **Contributor Workflow:**
   - Register at `/register` or log in at `/login`.
   - Submit a new disruption at `/report` (click the map to auto-fill coordinates, attach an optional photo, and enter an alternative route).
   - Confirm the report appears under `/my-contributions` with **PENDING** status (and does *not* appear publicly on the Live Map yet).
   - Test duplicate submission rejection by submitting the same category + road/coordinates again.
   - Test CSV export from **My Contributions**.
3. **Community Confirmation & Flagging:**
   - Sign in as a different user, open an **APPROVED** event's details page, click **Confirm This Report** or **Report Incorrect Information**, and verify repeated votes are blocked.
4. **Admin Verification Workflow:**
   - Sign in as `admin@routealert.org` and open `/admin`.
   - Approve or reject a `PENDING` report, edit event/alternative route details, inspect `Flagged Investigations`, mark an active event `RESOLVED`, and test user role management.
   - Verify notifications arrive in the contributor's top-bar notification bell.
5. **Automated Unit Tests:**
   ```bash
   mvn test
   ```
   Runs `ValidationAndModelTest` covering OOP polymorphism, coordinate/time-window validation, Haversine distance calculation, and BCrypt password verification.

---

## 8. Future Extensibility

- **Automated Alternative Routing:** `RouteSuggestionStrategy` is decoupled from `EventService` so OSRM, OpenRouteService, or Google Directions APIs can plug into `ManualRouteSuggestionService` cleanly.
- **Traffic APIs & GPS:** Map coordinates and radius matching (`EventService.calculateDistanceKm`) are ready for browser Geolocation API or external traffic feeds.
- **Role-Based Moderation & AI Duplicate Scoring:** `AdminService.annotatePotentialDuplicates` provides a clear hook for ML-based report scoring.
