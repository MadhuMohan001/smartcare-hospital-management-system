# SmartCare Backend

The backend uses Java 21, Spring Boot 3, and Maven. It provides patient registration/login, patient profiles, department and doctor management, weekly doctor schedules and available slots, appointment booking/status management, and secure queue operations with STOMP WebSocket updates. MySQL remains the persistence store, and the Hibernate schema mode is `none`; apply the documented database migration before using queue APIs.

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

`FRONTEND_URL` optionally configures the exact allowed browser origins for REST CORS and the WebSocket handshake. It defaults to `http://localhost:5173`; configure a comma-separated list of exact origins for deployed environments. Wildcard origins and credentialed CORS are not supported.

## Build and Test

From the repository root:

```powershell
cd backend
mvn clean test
# Optional full Maven lifecycle verification:
mvn clean verify
```

The default test suite includes MVC, service, security, DTO-validation, and
WebSocket authorization tests and does not require MySQL. Its service coverage
includes authentication, patients, doctors, schedules, departments,
appointments, and queue lifecycle rules. The latest local `mvn clean test` run
completed 100 tests: 97 passed and the three opt-in database tests were skipped.
No coverage plugin/report is configured, so no percentage is reported.

To run database integration tests, use a dedicated test database with the
application schema provisioned, apply the queue migration, configure `DB_URL`
(if needed), `DB_USERNAME`, and `DB_PASSWORD` as above, then opt in:

```powershell
$env:DB_INTEGRATION_TEST = "true"
mvn clean test
```

This runs all three MySQL-gated tests: `DatabaseConnectivityTest` executes
`SELECT 1`; `QueueConcurrencyIntegrationTest` checks simultaneous check-ins
receive distinct queue numbers; and `AppointmentConcurrencyIntegrationTest`
checks simultaneous requests for one doctor/time slot persist only one
appointment. They are skipped unless `DB_INTEGRATION_TEST=true`. The two
concurrency tests require the Phase V migration. Do not enable this flag against
production or an unknown database. Mocked service tests do not establish real
database locking or concurrency guarantees.

## Run the Application

```powershell
cd backend
mvn spring-boot:run
```

The application listens on port `8080` by default; override it with `SERVER_PORT` if needed. Startup requires `JWT_SECRET` and valid MySQL configuration. Missing or invalid JWT configuration fails startup with a safe configuration message. The connection-pool initialization timeout limits the initial database connection attempt to five seconds.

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

`/api/health`, `/api/auth/register`, and `/api/auth/login` are public. Other routes require authentication. Swagger/OpenAPI path patterns are permitted for development, but the documentation library/endpoints are not included yet.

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

Relationships are unidirectional and use lazy fetching where appropriate. No cascading operations are configured, so saving or deleting one entity will not implicitly save or delete related entities. Entities are persistence models only and must not be returned directly from REST endpoints; controllers map them to DTOs.

### Enums

- `UserRole`: `ROLE_PATIENT`, `ROLE_DOCTOR`, `ROLE_ADMIN`.
- `AppointmentStatus`: `BOOKED`, `CHECKED_IN`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`, `NO_SHOW`.
- `QueueEntryStatus`: `WAITING`, `CALLED`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`.
- `DoctorSchedule.dayOfWeek` uses `java.time.DayOfWeek`.

Enums are stored as strings so database values remain readable and are not tied to ordinal positions.

### Mapping Decisions

- Tables use explicit plural snake-case names. MySQL identity columns generate `Long` IDs.
- User email and department name are unique and non-null. Patient/doctor user links and queue-entry appointment links are one-to-one unique foreign keys.
- Consultation fees use `DECIMAL(10,2)`. Password storage allows up to 255 characters for a BCrypt hash; patient registration stores BCrypt-encoded passwords.
- User and appointment creation/update timestamps and notification creation timestamps are populated in UTC by JPA lifecycle callbacks.
- Doctor schedules have a unique constraint for the exact doctor, weekday, start-time, and end-time window. The schedule service also rejects overlapping windows.
- Queue numbers are unique per doctor and appointment date. They are permanent and are not reused after a queue entry is cancelled or completed. Active position is calculated at read time from emergency priority, check-in time, and queue number. Queue-number allocation locks the doctor row and is backed by a unique database constraint; direct database writes do not follow the service lock protocol.
- `User.role` is an enum as requested here. The architecture document describes a possible separate role table; that more configurable model is not implemented in this initial entity task.
- Hibernate schema generation remains `none` because no migrations have been established. Entity compilation and unit tests do not validate or create a MySQL schema.

Hibernate SQL statements are logged at DEBUG level for development; bind-parameter logging is not enabled.

## DTOs and Request Validation

Request DTOs are in `com.smartcare.dto.request`, response DTOs are in `com.smartcare.dto.response`, and the existing health response remains in `com.smartcare.dto`. DTOs define API input/output contracts; entities represent persistence state. Controllers should validate requests and map to DTOs rather than accepting or returning JPA entities.

Jakarta Validation constraints are declared on request record components. Controllers trigger them with `@Valid`; validation failures are translated into API errors by the global exception handler. Appointment dates use `@FutureOrPresent`, allowing today's date through DTO validation; the booking service additionally requires the appointment start time to be later than the current UTC time. Password fields exist only on request DTOs; response DTOs do not contain a password or hash. General patient and appointment responses omit address, emergency-contact, and appointment-reason fields to limit sensitive-data exposure.

Example booking request (details and access rules are documented in the workflow API section below):

```json
{
  "doctorId": 12,
  "appointmentDate": "2027-01-15",
  "startTime": "10:30:00",
  "reason": "Consultation"
}
```

Example `ApiResponse` envelope:

```json
{
  "success": true,
  "message": "Appointment booked.",
  "data": {
    "id": 42,
    "patientId": 7,
    "doctorId": 12,
    "appointmentDate": "2027-01-15",
    "startTime": "10:30:00",
    "endTime": "11:00:00",
    "status": "BOOKED"
  },
  "timestamp": "2026-11-27T05:00:00Z"
}
```

## Spring Security and JWT Infrastructure

The security configuration is stateless and uses bearer tokens. CSRF is disabled because requests authenticate with bearer tokens rather than browser-managed session cookies. `/api/health` and `/api/auth/**` are public; all other REST routes require authentication. CORS is enabled for `/api/**` and `/ws`, using the exact origins configured by `FRONTEND_URL` (default `http://localhost:5173`). The comma-separated allow-list accepts only `GET`, `POST`, `PUT`, `DELETE`, and preflight `OPTIONS`, and only the `Accept`, `Authorization`, and `Content-Type` headers. Credentialed CORS and wildcard origins are disabled. `/ws` permits the HTTP handshake only; STOMP `CONNECT` requires a JWT in its native `Authorization` header, and the inbound interceptor authorizes every queue subscription. Role-based authorization is applied to patient, doctor, administrator, schedule, appointment, and queue operations. Department and doctor browsing endpoints still require a valid authenticated token. Swagger/OpenAPI route patterns are also permitted for development, although no documentation dependency is included yet.

`JwtTokenService` signs HS256 access tokens with the user's email as the subject. It does not place roles in the token: the authentication filter loads the current `User` and role from the database for each request. The `User.active` field controls whether the account can be authenticated, and the existing `UserRole` values are preserved as `ROLE_*` authorities.

Set these variables before starting the application:

- `JWT_SECRET` is required. It must be Base64 that decodes to at least 32 random bytes for HS256. Invalid or missing values fail application startup without printing the secret.
- `JWT_EXPIRATION_MS` is optional and defaults to `86400000` (24 hours); it must be a positive number of milliseconds.

Generate and set these values in Git Bash on Windows, then start the backend in that same shell:

```bash
export JWT_SECRET="$(openssl rand -base64 32)"
export JWT_EXPIRATION_MS=86400000
export DB_URL="jdbc:mysql://localhost:3306/smartcare_db"
export DB_USERNAME="your-mysql-username"
read -rsp "MySQL password: " DB_PASSWORD
printf '\n'
export DB_PASSWORD
cd backend
mvn spring-boot:run
```

The command generates a new secret in the current shell; do not print it, commit it, or put it in source control. Changing the signing secret invalidates previously issued tokens. Public registration creates patient accounts only; users cannot select their own role. Token invalidation/logout and refresh-token handling are not implemented and require a separate design.

## Patient Registration and Login

These authentication endpoints are public and use the standard `ApiResponse` success envelope.

### Register a patient

`POST /api/auth/register` returns `201 Created`.

```json
{
  "fullName": "Taylor Patient",
  "email": "taylor@example.com",
  "password": "choose-a-strong-password",
  "phoneNumber": "+1-555-0101"
}
```

The response contains safe account fields only; the password and its stored hash are never returned:

```json
{
  "success": true,
  "message": "Registration successful.",
  "data": {
    "id": 1,
    "fullName": "Taylor Patient",
    "email": "taylor@example.com",
    "phoneNumber": "+1-555-0101",
    "role": "ROLE_PATIENT",
    "active": true,
    "createdAt": "2026-11-28T10:00:00",
    "updatedAt": "2026-11-28T10:00:00"
  },
  "timestamp": "2026-11-28T10:00:00Z"
}
```

Emails are trimmed and stored in lowercase. An existing email returns `409 Conflict`; invalid input returns `400 Bad Request`.

### Log in

`POST /api/auth/login` returns `200 OK`.

```json
{
  "email": "taylor@example.com",
  "password": "choose-a-strong-password"
}
```

Successful login returns a signed access token and safe user details:

```json
{
  "success": true,
  "message": "Login successful.",
  "data": {
    "accessToken": "<signed-token>",
    "tokenType": "Bearer",
    "expiresInMs": 86400000,
    "user": {
      "id": 1,
      "fullName": "Taylor Patient",
      "email": "taylor@example.com",
      "phoneNumber": "+1-555-0101",
      "role": "ROLE_PATIENT",
      "active": true,
      "createdAt": "2026-11-28T10:00:00",
      "updatedAt": "2026-11-28T10:00:00"
    }
  },
  "timestamp": "2026-11-28T10:00:00Z"
}
```

Invalid credentials and disabled accounts both return `401 Unauthorized` with the same generic message. For protected endpoints, set the Postman Authorization type to **Bearer Token** and paste the access token, or set this header manually:

```http
Authorization: Bearer YOUR_ACCESS_TOKEN
```

To try the API in Postman, start the backend with the database and JWT environment variables above, send the registration request, then use the same email/password at the login URL. Copy `data.accessToken` from the login response and attach it as a bearer token when requesting any protected API route. The JWT secret must remain configured in the shell that runs the backend.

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

## Patient, Department, Doctor, Schedule, and Appointment APIs

All endpoints in this section except the health and authentication routes require a valid JWT. Successful endpoints use the `ApiResponse` envelope unless noted as `204 No Content`. Requests are validated; malformed values and constraint violations return `400`, missing resources return `404`, duplicate/conflicting operations return `409`, unauthenticated requests return `401`, and authenticated callers without the required role or ownership return `403`.

### Patient profiles

| Method and path | Access | Behavior |
|---|---|---|
| `GET /api/patients/me` | Patient | Read the caller's profile. |
| `PUT /api/patients/me` | Patient | Update date of birth, gender, address, and emergency contact. |
| `GET /api/patients/{patientId}` | Patient owner, doctor with an appointment for that patient, or admin | Owners/admins receive the profile; assigned doctors receive only name, date of birth, and gender. |
| `PUT /api/patients/{patientId}` | Admin | Update a patient's profile. |
| `DELETE /api/patients/{patientId}` | Admin | Deactivate the patient's user account; returns `204`. |
| `GET /api/patients/me/appointments` | Patient | List the caller's appointments with optional `date`, `status`, and Spring paging parameters. |

`PUT /api/patients/me` request:

```json
{
  "dateOfBirth": "1990-04-15",
  "gender": "Female",
  "address": "100 Main Street",
  "emergencyContact": "555-0123"
}
```

### Departments and doctors

| Method and path | Access | Behavior |
|---|---|---|
| `GET /api/departments` / `GET /api/departments/{id}` | Authenticated | List active departments or read one active department. |
| `GET /api/departments/{id}/doctors` | Authenticated | Page through active doctors in the department. |
| `POST /api/departments` | Admin | Create a department; returns `201`. |
| `PUT /api/departments/{id}` | Admin | Update a department. |
| `DELETE /api/departments/{id}` | Admin | Soft-deactivate a department; returns `204`. |
| `GET /api/doctors` / `GET /api/doctors/{doctorId}` | Authenticated | Browse active doctors or read one active doctor. |
| `GET /api/doctors/search?name=...&departmentId=...` | Authenticated | Search active doctors; either filter may be omitted. |
| `GET /api/doctors/department/{departmentId}` | Authenticated | Page through doctors in a department. |
| `GET /api/doctors/me` | Doctor | Read the caller's doctor profile. |
| `PUT /api/doctors/me` | Doctor | Update the caller's name, phone, specialization, and qualification. |
| `POST /api/doctors` | Admin | Create a doctor account and profile; returns `201`. The admin supplies an initial password, which is BCrypt-encoded before saving. |
| `PUT /api/doctors/{doctorId}` | Admin | Update doctor and department details. |
| `DELETE /api/doctors/{doctorId}` | Admin | Soft-deactivate a doctor; returns `204`. |

Admin doctor creation body (the `profile` uses the fields from `DoctorRequest`):

```json
{
  "profile": {
    "fullName": "Dr. Alex Example",
    "email": "alex@example.com",
    "phoneNumber": "555-0144",
    "departmentId": 2,
    "specialization": "Cardiology",
    "qualification": "MD",
    "experienceYears": 8,
    "consultationFee": 125.00,
    "averageConsultationMinutes": 30
  },
  "initialPassword": "set-a-temporary-password"
}
```

### Doctor schedules and available slots

| Method and path | Access | Behavior |
|---|---|---|
| `GET /api/doctors/{doctorId}/schedules` | Authenticated | List active weekly schedules. |
| `GET /api/doctors/{doctorId}/slots?date=YYYY-MM-DD` | Authenticated | Return future, unbooked slots for that date. |
| `POST /api/doctors/{doctorId}/schedules` | Owning doctor or admin | Create a weekly schedule; returns `201`. |
| `PUT /api/schedules/{scheduleId}` | Owning doctor or admin | Change a schedule. |
| `DELETE /api/schedules/{scheduleId}` | Owning doctor or admin | Soft-deactivate a schedule; returns `204`. |

Schedule request:

```json
{
  "dayOfWeek": "MONDAY",
  "startTime": "09:00:00",
  "endTime": "12:00:00",
  "slotDurationMinutes": 30
}
```

Schedule windows must have positive duration and cannot overlap another active schedule for the same doctor and weekday. Slot start times follow the configured duration grid. Date/time values are evaluated in UTC; times must have whole-minute precision.

### Appointments

| Method and path | Access | Behavior |
|---|---|---|
| `POST /api/appointments` | Patient | Book an available future slot; patient identity comes from the JWT, not the request. Returns `201`. |
| `GET /api/appointments/my` | Patient | List the caller's appointments; optional `date`, `status`, `page`, `size`, and `sort` query parameters. |
| `GET /api/appointments/{appointmentId}` | Patient owner, assigned doctor, or admin | Read one appointment. |
| `GET /api/appointments/doctor/{doctorId}` | Owning doctor or admin | List appointments for a doctor with optional date/status filters and paging. |
| `GET /api/appointments` | Admin | Search all appointments with optional date/status filters and paging. |
| `PUT /api/appointments/{appointmentId}/cancel` | Patient who owns a future booked appointment | Cancel the appointment. No cancellation reason is collected or persisted. |
| `PUT /api/appointments/{appointmentId}/status` | Assigned doctor or admin | Apply a permitted appointment status transition. |

Booking request:

```json
{
  "doctorId": 12,
  "appointmentDate": "2027-01-15",
  "startTime": "10:30:00",
  "reason": "Consultation"
}
```

The service checks the active doctor, department, schedule, slot grid, patient/doctor conflicts, and future date/time before saving. Concurrent bookings for the same doctor or patient are serialized with database row locks. Cancelled appointments no longer reserve a slot. A patient check-in creates the queue entry and changes `BOOKED` to `CHECKED_IN` atomically. Queue operations drive later transitions to `IN_PROGRESS`, `COMPLETED`, or `CANCELLED`; the appointment status endpoint delegates those transitions through the queue workflow. A booking cannot be marked `NO_SHOW` before its start time. Cancellation reasons are not persisted.

Example appointment response data:

```json
{
  "id": 42,
  "patientId": 7,
  "doctorId": 12,
  "appointmentDate": "2027-01-15",
  "startTime": "10:30:00",
  "endTime": "11:00:00",
  "status": "BOOKED",
  "createdAt": "2026-11-28T10:00:00",
  "updatedAt": "2026-11-28T10:00:00"
}
```

To try these flows in Postman, register and log in as a patient, then add the login response's token as **Authorization → Bearer Token**. Create departments, doctor accounts, and schedules as an admin (or add the token for the owning doctor to manage that doctor's schedule). Use the slots endpoint to find a valid date/time, then book as the patient. The shared header for protected API requests is:

```http
Authorization: Bearer YOUR_ACCESS_TOKEN
```

## Queue Management and Real-Time Updates

Queue dates use the appointment date in UTC. Patients can check in only for their own `BOOKED` appointment, and only on that UTC calendar date; the check-in timestamp is recorded in UTC. The check-in endpoint does not accept a patient ID, doctor ID, queue number, or priority from the client.

| Method and path | Access | Behavior |
|---|---|---|
| `POST /api/queue/check-in` | Patient | Atomically changes an eligible appointment to `CHECKED_IN`, creates its `WAITING` entry, and returns `201`. |
| `GET /api/queue/my?date=YYYY-MM-DD` | Patient | List only the caller's queue entries for the date (defaults to today UTC); terminal entries are included with a null position. |
| `GET /api/queue/{doctorId}?date=YYYY-MM-DD` | Owning doctor or admin | View that doctor's active queue. Admin access is read-only and the response contains no patient or appointment identifiers. |
| `GET /api/queue/{doctorId}/position?date=YYYY-MM-DD` | Patient | Return the caller's own active entry or entries for that doctor/date. |
| `GET /api/queue/{doctorId}/next?date=YYYY-MM-DD` | Owning doctor or admin | Preview the highest-priority waiting entry without changing its state. |
| `POST /api/queue/{doctorId}/call-next` | Owning doctor | Atomically call the next waiting patient in today's UTC queue. |
| `PUT /api/queue/{queueEntryId}/call` | Owning doctor | Call a specific waiting entry. |
| `PUT /api/queue/{queueEntryId}/start` | Owning doctor | Start a called consultation and update the appointment to `IN_PROGRESS`. |
| `PUT /api/queue/{queueEntryId}/complete` | Owning doctor | Complete an in-progress entry and its appointment. |
| `PUT /api/queue/{queueEntryId}/cancel` | Owning patient or owning doctor | Patients may cancel their own waiting entries; doctors may cancel waiting or called entries. |
| `PUT /api/queue/{queueEntryId}/priority` | Owning doctor | Set priority to `0` (normal) or `1` (emergency) while the entry is waiting. The change is audited. |

Check-in body:

```json
{
  "appointmentId": 42
}
```

Safe queue response:

```json
{
  "success": true,
  "message": "Appointment checked in.",
  "data": {
    "id": 88,
    "doctorId": 12,
    "queueDate": "2027-01-15",
    "queueNumber": 1,
    "status": "WAITING",
    "priority": 0,
    "position": 1,
    "checkedInAt": "2027-01-15T09:10:00",
    "calledAt": null,
    "startedAt": null,
    "completedAt": null
  },
  "timestamp": "2027-01-15T09:10:00Z"
}
```

Queue numbers start at 1 for each doctor/date and remain permanent; cancelled and completed entries do not cause numbers to be reused. Position is a one-based, dynamic rank across `WAITING`, `CALLED`, and `IN_PROGRESS` entries, ordered by priority descending, then check-in time, then permanent queue number. Completed and cancelled entries have no active position. Emergency priority is assigned only by the owning doctor and the audit table stores the old/new priority, user, and UTC change time. Admins may monitor queues but cannot call patients or change priority. No AI or automatic clinical triage is involved.

Allowed queue transitions are `WAITING → CALLED → IN_PROGRESS → COMPLETED`. A patient may cancel only their own waiting entry; the owning doctor may cancel a waiting or called entry. These changes and their appointment status updates occur in one transaction. Estimated wait time is deferred because the application has no verified historical duration data.

### STOMP WebSocket

The endpoint is `ws://localhost:8080/ws` (or `wss://` behind TLS). The HTTP handshake is permitted only from origins in `FRONTEND_URL`; the default is `http://localhost:5173`. Configure the production frontend origin through that environment variable. A STOMP client provides its token in the `CONNECT` frame; the STOMP `Authorization: Bearer YOUR_ACCESS_TOKEN` header is mandatory.

- Patients may subscribe only to `/user/queue/my`; user destinations are bound to the authenticated email, never a client-supplied user ID.
- Doctors may subscribe only to `/topic/queues/{theirDoctorId}`.
- Admins may subscribe to `/topic/queues/{doctorId}` for monitoring. Queue messages are sanitized and contain no patient identifiers or appointment details.
- Client `SEND` frames are rejected. REST endpoints are the only queue mutation path.
- Updates are published after transaction commit to the patient's user destination and the doctor's queue topic. The built-in simple broker is in-memory and is intended for a single application instance.

Example STOMP `CONNECT` header:

```text
Authorization: Bearer YOUR_ACCESS_TOKEN
```

### Apply the Phase V database migration

Back up the database first. From the repository root, open the MySQL client for `smartcare_db` and run the migration:

```sql
SOURCE database/migrations/V5__queue_management.sql;
```

The script backfills `queue_date` from each related appointment date, adds `started_at`, the unique doctor/date/queue-number constraint, queue indexes, and the priority audit table. Review the duplicate-number query emitted by the script before the unique constraint is applied; resolve any pre-existing duplicate numbers while preserving their intended order. The existing one-to-one `appointment_id` mapping remains unique. The migration is manual because no migration framework is configured; `ddl-auto` remains `none`.

To run MySQL-specific verification after migration and environment setup:

```powershell
$env:DB_INTEGRATION_TEST = "true"
mvn clean test
```

The appointment and queue integration tests check concurrent booking and queue
numbering against the configured MySQL database. Do not treat them as executed
unless they run without being skipped. Unit tests alone do not prove MySQL
locking behavior.

## Repository Layer

Spring Data JPA repository interfaces are in `com.smartcare.repository`. Each repository extends `JpaRepository`, which provides common persistence operations such as saving, deleting, finding by ID, paging, and sorting. Spring Data derives the additional queries from method names and the entity property paths; for example, `findByUser_Id` follows the entity's `user` relationship to its `id`. Methods returning `Page` accept a `Pageable` argument to limit and page potentially large results.

Business rules and role/ownership checks live in the service and controller layers; repositories provide ordinary queries plus the locking reads used during schedule changes, appointment booking, and queue mutations. Hibernate schema generation remains disabled; apply the queue migration above before using the new queue fields and audit table.
