# SmartCare Frontend

The SmartCare frontend is a JavaScript React single-page application built with
Vite. It provides role-based views for patients, doctors, and administrators and
uses the existing Spring Boot API.

## Requirements

- Node.js 20.x, 22.x, or 24+
- npm
- The SmartCare backend running and reachable from the browser

## Install and run

From the `frontend/` directory:

```sh
npm install
```

Copy `.env.example` to `.env` and set the backend API base URL:

```dotenv
VITE_API_BASE_URL=http://localhost:8080/api
```

Optionally set a WebSocket endpoint if the backend is not at the same host and
port:

```dotenv
VITE_WS_URL=ws://localhost:8080/ws
```

Start the development server:

```sh
npm run dev
```

Vite prints the local URL (normally `http://localhost:5173`). Restart the dev
server after changing environment variables. Do not put credentials, JWTs, or
other secrets in `.env` or frontend source code.

## Tests and production build

```sh
npm test
npm run build
```

The tests use Vitest, jsdom, and React Testing Library with mocked API and
WebSocket boundaries. They cover authentication/session handling, protected
and role-based routes, patient doctor/profile/appointment flows, doctor
appointments and queue actions, admin dashboard/department/doctor/patient
pages, and API error states. The latest run passed 31 tests across 19 files.
The production build is checked separately with `npm run build`. These tests do
not verify connectivity to a live backend, MySQL, or WebSocket server. No
coverage percentage is claimed because no coverage report is configured.

## Backend connection and authentication

The Axios client uses `VITE_API_BASE_URL`, unwraps the backend `ApiResponse.data`
payload, and attaches the session's JWT to protected requests. HTTP 401 clears
the local session; HTTP 403 is shown as an authorization error without logging
the user out.

Configure the backend's `FRONTEND_URL` to the exact browser origin that serves
this app (by default, `http://localhost:5173`). The backend applies this
allow-list to API CORS and the `/ws` WebSocket handshake; use the same deployed
frontend origin in the backend environment. Credentialed CORS is not used.

Login and patient registration use the existing endpoints:

- `POST /api/auth/login`
- `POST /api/auth/register`

The frontend stores the access token and safe user information in
`sessionStorage`; passwords are not stored. Patient self-registration does not
offer a role selector. The backend remains responsible for authorization and
access control.

Protected API calls send:

```http
Authorization: Bearer YOUR_ACCESS_TOKEN
```

## Routes and roles

| Route prefix | Role | Main capabilities |
| --- | --- | --- |
| `/login`, `/register` | Public | Sign in and patient registration |
| `/patient/*` | `ROLE_PATIENT` | Profile, doctor discovery, appointments, own queue |
| `/doctor/*` | `ROLE_DOCTOR` | Profile, appointments, schedule, daily queue |
| `/admin/*` | `ROLE_ADMIN` | Dashboard, doctor and department management, appointments and queues |

Unauthenticated users are redirected to login. Authenticated users who do not
have the required role are sent to their own dashboard. These frontend checks
are for navigation and user experience; they do not replace backend security.

## Known backend limitations

- The backend does not currently expose an admin patient-list/search endpoint.
  The admin patient page therefore looks up a patient by ID rather than listing
  all patients.
- Queue responses intentionally omit identifying patient and appointment
  details; queue views show only the fields supplied by the backend.
- Doctor response data does not include account email, although doctor updates
  require it. The admin edit form asks for the email when saving an update.
- The STOMP client connects to the configured backend WebSocket endpoint using
  the JWT and backend-provided destinations. Live WebSocket integration has not
  been verified as part of the mocked frontend test suite.
