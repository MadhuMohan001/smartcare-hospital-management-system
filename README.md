# SmartCare Hospital Appointment and Queue Management

SmartCare is a Java and React application for patient appointments and hospital queue management. The current implementation includes JWT-authenticated REST APIs, role-specific dashboards, appointment scheduling, queue operations, and authenticated STOMP updates. AI, payments, and external paid services are not part of this phase.

## Architecture

```text
Browser (React/Vite)
  ├─ Axios REST calls with Authorization: Bearer <JWT>
  └─ STOMP over WebSocket (/ws), JWT in CONNECT headers
                 │
                 ▼
Spring Boot 3.5.7 / Java 21
  ├─ Controllers → services → Spring Data JPA repositories
  ├─ Spring Security and JWT authorization
  ├─ STOMP queue authorization and after-commit notifications
  └─ MySQL
```

The backend is in [`backend/`](backend/), the React frontend is in
[`frontend/`](frontend/), and the manually applied queue migration is in
[`database/migrations/`](database/migrations/). Detailed backend setup and
workflow contracts are also in [`backend/README.md`](backend/README.md).

## Prerequisites

- Java 21
- Maven 3.9+
- MySQL 8+
- Node.js 20.x, 22.x, or 24+, with npm

The backend uses the configured MySQL datasource. It does not include an H2
test database fallback.

## Database setup and migrations

Create the `smartcare_db` database in MySQL, then provision the base tables
required by the application. This repository currently contains only
`V5__queue_management.sql`; it does not contain V1–V4 or a base-schema creation
script, and no migration framework runs SQL automatically. The application has
`spring.jpa.hibernate.ddl-auto=none`.

Before queue APIs are used:

1. Back up the target database.
2. Confirm the pre-existing `users`, `appointments`, and `queue_entries` tables
   and their foreign keys are present.
3. Run the duplicate-number query in the migration and resolve any returned
   rows before adding its unique constraint.
4. Apply the migration once, from the repository root, using the MySQL client:

   ```sql
   SOURCE database/migrations/V5__queue_management.sql;
   ```

The migration backfills queue dates and adds the queue uniqueness constraint,
indexes, and priority audit table. Do not apply it to a database that has not
been provisioned with the required base tables.

## Environment configuration

Spring Boot reads environment variables from the process that starts Maven; it
does not automatically load the repository's `.env` file. Do not commit `.env`
or print credential values.

Backend variables:

| Variable | Purpose | Default |
| --- | --- | --- |
| `DB_URL` | MySQL JDBC URL | `jdbc:mysql://localhost:3306/smartcare_db` |
| `DB_USERNAME` | MySQL account | Required |
| `DB_PASSWORD` | MySQL password | Required |
| `JWT_SECRET` | Base64-encoded random secret of at least 32 bytes | Required |
| `JWT_EXPIRATION_MS` | Access token lifetime in milliseconds | `86400000` |
| `SERVER_PORT` | Backend HTTP port | `8080` |
| `FRONTEND_URL` | Comma-separated, exact browser origins allowed by REST CORS and the WebSocket handshake | `http://localhost:5173` |

For local development in PowerShell, set the database credentials and generate
a fresh JWT secret in the same shell used to run Maven:

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/smartcare_db"
$env:DB_USERNAME = Read-Host "MySQL username"
$securePassword = Read-Host "MySQL password" -AsSecureString
$env:DB_PASSWORD = (New-Object System.Net.NetworkCredential("", $securePassword)).Password
$bytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
$rng.Dispose()
$env:JWT_SECRET = [Convert]::ToBase64String($bytes)
$env:FRONTEND_URL = "http://localhost:5173"
```

Set `FRONTEND_URL` to the exact deployed frontend origin in each deployment
environment. Multiple origins may be comma-separated. Wildcard origins are
rejected; credentialed CORS is disabled because the application uses bearer
headers rather than cookies.

Frontend variables are read at Vite build time:

- `VITE_API_BASE_URL` defaults to `http://localhost:8080/api`.
- `VITE_WS_URL` is optional and defaults to the `/ws` endpoint derived from
  `VITE_API_BASE_URL`.

Copy [`frontend/.env.example`](frontend/.env.example) to `frontend/.env` and set
the API base URL as needed. Never put a JWT, database password, or backend
secret in a `VITE_*` variable; Vite exposes those values to browser code.

## Start the application

Start the backend from a shell containing its environment variables:

```powershell
Set-Location .\backend
mvn spring-boot:run
```

In another terminal:

```powershell
Set-Location .\frontend
Copy-Item .env.example .env
npm install
npm run dev
```

The frontend is normally served at `http://localhost:5173` and the API at
`http://localhost:8080`. The backend must be reachable from the user's browser.

## REST API integration

Successful REST operations use the `ApiResponse` envelope (`success`,
`message`, `data`, `timestamp`), except operations documented as `204 No
Content`. Requests use JSON and protected calls carry:

```http
Authorization: Bearer YOUR_ACCESS_TOKEN
```

| Workflow | Actual backend endpoints | Access |
| --- | --- | --- |
| Health | `GET /api/health` | Public |
| Registration and login | `POST /api/auth/register`, `POST /api/auth/login` | Public; registration creates patients only |
| Patient profile | `GET /api/patients/me`, `PUT /api/patients/me`, `GET /api/patients/{id}` | Patient; profile-by-ID is ownership/role checked |
| Doctor and department browsing | `GET /api/doctors`, `GET /api/doctors/search`, `GET /api/doctors/{id}`, `GET /api/departments`, `GET /api/departments/{id}/doctors` | Authenticated |
| Doctor profile and accounts | `GET/PUT /api/doctors/me`, `POST /api/doctors`, `PUT/DELETE /api/doctors/{id}` | Doctor self-service; account management is admin-only |
| Schedules and availability | `GET/POST /api/doctors/{id}/schedules`, `GET /api/doctors/{id}/slots?date=YYYY-MM-DD`, `PUT/DELETE /api/schedules/{id}` | Authenticated reads; owning doctor or admin manages schedules |
| Department management | `POST/PUT/DELETE /api/departments[/{id}]` | Admin |
| Appointments | `POST /api/appointments`, `GET /api/appointments/my`, `GET /api/appointments/doctor/{id}`, `GET /api/appointments`, `GET /api/appointments/{id}`, `PUT /api/appointments/{id}/cancel`, `PUT /api/appointments/{id}/status` | Patient, assigned doctor, or admin according to operation |
| Queue | `POST /api/queue/check-in`, `GET /api/queue/my`, `GET /api/queue/{doctorId}`, `GET /api/queue/{doctorId}/position`, `GET /api/queue/{doctorId}/next`, `POST /api/queue/{doctorId}/call-next`, `PUT /api/queue/{entryId}/call`, `/start`, `/complete`, `/cancel`, `/priority` | Patient, assigned doctor, or admin according to operation; backend enforces ownership |

There is no backend logout or token-revocation endpoint. Frontend logout clears
the local `sessionStorage` session; an already-issued JWT remains valid until
expiry. Patient and doctor identity is derived from the authenticated principal
for protected operations, not trusted from a client-supplied user ID.

The frontend uses the real response contracts: paged collection endpoints
return Spring `Page` data with `content` and paging metadata; appointments use
`patientId`, `doctorId`, and status values such as `BOOKED` and `CHECKED_IN`;
queue DTOs expose status, number, priority, position, and timestamps, but no
patient or appointment identifiers. There is no admin patient-list/search
endpoint, so the admin UI supports lookup by patient ID only.

## CORS, authentication, and authorization

REST CORS is enabled for `/api/**` and `/ws` using the exact origins in
`FRONTEND_URL`. The default permits the Vite origin `http://localhost:5173`.
Only `GET`, `POST`, `PUT`, `DELETE`, and preflight `OPTIONS` are allowed, with
`Accept`, `Authorization`, and `Content-Type` headers. Credentialed requests
and wildcard origins are not enabled. The WebSocket handshake uses the same
origin allow-list.

Login returns `data.accessToken`, `data.tokenType` (`Bearer`),
`data.expiresInMs`, and safe user data including `role`. The backend reloads
current roles and account-enabled status from the database for each
authentication. Frontend route guards are only a navigation aid; Spring
Security and service-level ownership checks are authoritative.

## Queue WebSocket/STOMP

The WebSocket endpoint is `/ws` (`ws://localhost:8080/ws` locally; use `wss://`
behind TLS). The browser sends the JWT in the STOMP `CONNECT` native header,
never in a URL:

```text
Authorization: Bearer YOUR_ACCESS_TOKEN
```

The server validates the token and checks the database account on `CONNECT`.
Patients subscribe to `/user/queue/my`; doctors subscribe only to
`/topic/queues/{theirDoctorId}`. Administrators may monitor doctor queue topics.
The server rejects unsupported subscriptions and client `SEND` frames. Queue
messages use the sanitized `QueueEntryResponse` shape and are published only
after the database transaction commits. The frontend reconnects with a five
second delay and deactivates the STOMP client when the queue view unmounts or
the session ends.

## Testing

Backend unit and MVC/security tests:

```powershell
Set-Location .\backend
mvn clean test
```

The default suite does not require MySQL. The opt-in `DatabaseConnectivityTest`,
`QueueConcurrencyIntegrationTest`, and `AppointmentConcurrencyIntegrationTest`
use the configured MySQL datasource only when `DB_INTEGRATION_TEST=true`. The
queue test also requires the V5 migration. Run these only against a dedicated
test database with the application schema provisioned; do not point them at
production data:

```powershell
$env:DB_INTEGRATION_TEST = "true"
mvn clean test
```

Frontend tests and production build:

```powershell
Set-Location .\frontend
npm test
npm run build
```

The default backend suite covers authentication/JWT, roles and ownership,
controller validation and responses, service business rules for patients,
doctors, schedules, departments, appointments and queues, WebSocket
authorization, and exception handling. The latest local run completed 100
tests: 97 passed and the three opt-in MySQL tests were skipped. Frontend tests
use Vitest and React Testing Library to check authentication and route guards,
patient, doctor, and admin workflows, API errors, and queue/WebSocket behavior.
The latest run passed 31 tests across 19 files. There is no configured coverage
report, so no coverage percentage is claimed.

Frontend tests mock API and STOMP boundaries. They do not prove live REST,
MySQL, or WebSocket integration. For manual integration, start MySQL and the
backend with the environment above, apply the migration after the base schema,
then exercise the role-specific workflows using test accounts and data.

## Common integration errors

- **Backend startup fails:** check Java 21, MySQL availability, `DB_URL`,
  `DB_USERNAME`, `DB_PASSWORD`, and a Base64 `JWT_SECRET` containing at least
  32 random bytes.
- **Browser reports a CORS error:** set `FRONTEND_URL` to the exact origin
  shown in the browser address bar, then restart the backend. Do not add a
  wildcard origin.
- **401 Unauthorized:** log in again and send the returned access token as a
  bearer token; expired sessions are cleared by the frontend.
- **403 Forbidden:** confirm the account role and ownership. Hiding a route in
  React does not grant API permission.
- **409 Conflict:** the slot, email, check-in, or queue operation conflicts
  with current data; refresh the relevant view before retrying.
- **Queue schema errors:** back up the database, verify base tables, and apply
  the Phase V migration only once after reviewing its duplicate-number query.
- **No live queue updates:** check the `/ws` endpoint, `FRONTEND_URL`, TLS
  scheme (`ws`/`wss`), and the STOMP `Authorization` CONNECT header.

## Current limitations

- Base database schema migrations V1–V4 are not included in this repository.
- Logout is client-side only; access tokens are not revoked before expiration.
- Admin patient listing/search is not provided by the backend.
- Queue messages intentionally contain no patient identifiers or clinical
  details.
- Real external deployment, MySQL migration, and browser-based role workflows
  must be verified in the target environment; mocked tests are not a substitute.
