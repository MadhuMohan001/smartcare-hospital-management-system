# SmartCare Backend

The backend uses Java 21, Spring Boot 3, and Maven. It exposes an unauthenticated health endpoint and defines the initial hospital domain persistence model. REST APIs, authentication, and business workflows are not implemented.

## Prerequisites

- Java 21. The Maven compiler targets Java 21 bytecode and APIs.
- Maven 3.9 or newer.
- MySQL Server running locally.
- A MySQL account with access to the `smartcare_db` database.

## Create the Database

Connect to MySQL as an administrator:

```powershell
mysql -u root -p
```

Create the development database:

```sql
CREATE DATABASE smartcare_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;
```

Use an existing MySQL account that has access to this database. The application does not create database users or grant privileges.

## Configure Environment Variables

`DB_URL` is optional and defaults to `jdbc:mysql://localhost:3306/smartcare_db`. Set the username and password for your MySQL account in the PowerShell session that will run Maven:

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/smartcare_db"
$env:DB_USERNAME = Read-Host "MySQL username"
$securePassword = Read-Host "MySQL password" -AsSecureString
$env:DB_PASSWORD = (New-Object System.Net.NetworkCredential("", $securePassword)).Password
```

The database password is read without echoing it and is not stored in the repository. `DB_USERNAME` and `DB_PASSWORD` are required; there are no credential defaults.

## Build and Test

From the repository root:

```powershell
cd backend
mvn clean verify
```

The default test suite includes the health endpoint MVC test and does not require MySQL. To run the database connectivity integration test, first configure `DB_URL` (if needed), `DB_USERNAME`, and `DB_PASSWORD` as above, then opt in:

```powershell
$env:DB_INTEGRATION_TEST = "true"
mvn -Dtest=DatabaseConnectivityTest test
```

The integration test executes `SELECT 1` against the configured database. It is skipped unless `DB_INTEGRATION_TEST=true`.

## Run the Application

```powershell
cd backend
mvn spring-boot:run
```

The application listens on port `8080` by default; override it with `SERVER_PORT` if needed. Startup fails if the configured MySQL server or credentials are unavailable. The connection-pool initialization timeout limits the initial connection attempt to five seconds; the startup exception includes the underlying connection or authentication cause.

## Verify the Database and Health Endpoint

Run the opt-in connectivity test to verify MySQL access. The health endpoint is a process health check, not a database health check. With the application running, verify the endpoint separately:

```powershell
curl.exe http://localhost:8080/api/health
```

Expected response:

```json
{
  "status": "UP",
  "application": "SmartCare Backend"
}
```

Only `/api/health` is permitted by the initial security configuration. Other routes remain denied.

## Hospital Domain Entities

Entities are in `com.smartcare.entity`; enums are in `com.smartcare.entity.enums`.

| Entity | Purpose and relationships |
|---|---|
| `User` | Shared account details and a `UserRole`. |
| `Patient` | Patient profile; one-to-one with `User`. |
| `Doctor` | Doctor profile; one-to-one with `User`, many-to-one with `Department`. |
| `Department` | Hospital department; may be referenced by many doctors. |
| `DoctorSchedule` | Weekly schedule; many-to-one with `Doctor`. |
| `Appointment` | Patient visit reservation; many-to-one with `Patient` and `Doctor`. |
| `QueueEntry` | Queue record; one-to-one with `Appointment`, many-to-one with `Patient` and `Doctor`. |
| `Notification` | User notification; many-to-one with `User`. |

Relationships are unidirectional and use lazy fetching where appropriate. No cascading operations are configured, so saving or deleting one entity will not implicitly save or delete related entities. Entities are persistence models only and must not be returned directly from REST endpoints; use DTOs when API work begins.

### Enums

- `UserRole`: `ROLE_PATIENT`, `ROLE_DOCTOR`, `ROLE_ADMIN`.
- `AppointmentStatus`: `BOOKED`, `CHECKED_IN`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`, `NO_SHOW`.
- `QueueEntryStatus`: `WAITING`, `CALLED`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`.
- `DoctorSchedule.dayOfWeek` uses `java.time.DayOfWeek`.

Enums are stored as strings so database values remain readable and are not tied to ordinal positions.

### Mapping Decisions

- Tables use explicit plural snake-case names. MySQL identity columns generate `Long` IDs.
- User email and department name are unique and non-null. Patient/doctor user links and queue-entry appointment links are one-to-one unique foreign keys.
- Consultation fees use `DECIMAL(10,2)`. Password storage allows up to 255 characters for a future BCrypt hash; this model does not hash or authenticate passwords.
- User and appointment creation/update timestamps and notification creation timestamps are populated in UTC by JPA lifecycle callbacks.
- Doctor schedules have a unique constraint for the exact doctor, weekday, start-time, and end-time window. This prevents exact duplicates but not overlapping schedules.
- Queue numbers are not globally unique. Enforcing uniqueness per doctor and appointment date requires the date to be part of a database constraint; because the requested queue fields do not include a queue date, this needs a later migration/design decision. Appointment double-booking and concurrent queue assignment also require transactional logic and database-level protection; entity constraints alone do not solve them.
- `User.role` is an enum as requested here. The architecture document describes a possible separate role table; that more configurable model is not implemented in this initial entity task.
- Hibernate schema generation remains `none` because no migrations have been established. Entity compilation and unit tests do not validate or create a MySQL schema.

Hibernate SQL statements are logged at DEBUG level for development; bind-parameter logging is not enabled.

## DTOs and Request Validation

Request DTOs are in `com.smartcare.dto.request`, response DTOs are in `com.smartcare.dto.response`, and the existing health response remains in `com.smartcare.dto`. DTOs define API input/output contracts; entities represent persistence state. Controllers should validate requests and map to DTOs rather than accepting or returning JPA entities.

Jakarta Validation constraints are declared on request record components. A future controller can trigger them with `@Valid`; validation failures can then be translated into API errors by the separately planned exception-handling layer. Appointment dates use `@FutureOrPresent`, allowing bookings for today. Password fields exist only on request DTOs; response DTOs do not contain a password or hash. General patient and appointment responses omit address, emergency-contact, and appointment-reason fields to limit sensitive-data exposure.

Example request:

```json
{
  "doctorId": 12,
  "appointmentDate": "2026-11-27",
  "startTime": "10:30:00",
  "reason": "Consultation"
}
```

Illustrative response envelope (API endpoints are not implemented yet):

```json
{
  "success": true,
  "message": "Appointment retrieved",
  "data": {
    "id": 42,
    "patientId": 7,
    "doctorId": 12,
    "appointmentDate": "2026-11-27",
    "startTime": "10:30:00",
    "endTime": "11:00:00",
    "status": "BOOKED"
  },
  "timestamp": "2026-11-27T05:00:00Z"
}
```

## Centralized Exception Handling

`GlobalExceptionHandler` is a `@RestControllerAdvice` that translates exceptions from request handling into a consistent `ApiErrorResponse`. Unlike `@ControllerAdvice`, which can be used with view-based controllers, `@RestControllerAdvice` applies response-body semantics to its handler methods.

Custom runtime exceptions in `com.smartcare.exception` are intended for service-layer use:

- `ResourceNotFoundException` → 404 Not Found.
- `DuplicateResourceException` → 409 Conflict.
- `BadRequestException` → 400 Bad Request.

Validation failures, malformed request bodies, and parameter type mismatches return 400. Data-integrity conflicts return 409 without database details. Unexpected exceptions return a generic 500 response; internal exception details are not sent to clients. Custom exception messages intended for clients should be safe and must not contain credentials, identifiers, or sensitive patient information.

Example validation error:

```json
{
  "success": false,
  "message": "Validation failed",
  "status": 400,
  "error": "Bad Request",
  "timestamp": "2026-11-27T10:00:00Z",
  "path": "/api/example",
  "validationErrors": {
    "email": "Email must be valid.",
    "password": "Password is required."
  }
}
```

## Repository Layer

Spring Data JPA repository interfaces are in `com.smartcare.repository`. Each repository extends `JpaRepository`, which provides common persistence operations such as saving, deleting, finding by ID, paging, and sorting. Spring Data derives the additional queries from method names and the entity property paths; for example, `findByUser_Id` follows the entity's `user` relationship to its `id`. Methods returning `Page` accept a `Pageable` argument to limit and page potentially large results.

Repositories provide data access only. They do not implement appointment booking, authorization, or concurrency rules; those belong in later service-layer work.
