# SmartCare System Architecture

## Overview

SmartCare is planned as a modular full-stack hospital appointment and queue management system.

The core application consists of a React frontend, a Java Spring Boot REST API, a MySQL database, and WebSocket-based real-time communication. The optional Python AI microservice will enhance the system only after the core application is complete. SmartCare must remain fully functional when the AI service is unavailable.

## Logical Architecture

```mermaid
flowchart LR
    P[Patient] --> F[React Frontend]
    D[Doctor] --> F
    A[Admin] --> F

    F -->|HTTPS / REST / JSON| B[Spring Boot API]
    F <-->|STOMP over WebSocket| W[WebSocket Endpoint]
    W --> B

    B --> S[Spring Services]
    S --> R[Spring Data JPA Repositories]
    R --> DB[(MySQL)]

    B -.->|Optional HTTP API| AI[Python AI Microservice]
    AI -.-> B

    subgraph Browser
        F
    end

    subgraph Core Java Application
        B
        W
        S
        R
    end

    subgraph Optional Components
        AI
    end
```

## React Frontend Architecture

The frontend is planned as a component-based React application using JavaScript.

- **React Router** manages page and role-based navigation.
- **Axios** communicates with backend REST endpoints and attaches the JWT access token.
- **Reusable components** render forms, tables, dialogs, cards, and queue status views.
- **Feature modules** group code by patient, doctor, admin, authentication, and shared functionality.
- **Context or feature state** manages authenticated-user details and UI state. A dedicated state library may be added only if application complexity requires it.
- **WebSocket client** subscribes to authorized queue and appointment updates.
- **Environment variables** configure backend and WebSocket URLs; secrets must not be stored in the browser.

Recommended feature-oriented structure:

```text
frontend/
|-- src/
|   |-- app/
|   |-- components/
|   |-- features/
|   |   |-- auth/
|   |   |-- appointments/
|   |   |-- queue/
|   |   |-- patient/
|   |   |-- doctor/
|   |   `-- admin/
|   |-- services/
|   |-- routes/
|   `-- assets/
`-- public/
```

## Spring Boot Layered Architecture

```mermaid
flowchart TD
    C[Controller / REST Resource] --> DTO[Request and Response DTO]
    DTO --> VC[Validation]
    VC --> SV[Service Interface]
    SV --> SI[Service Implementation]
    SI --> RP[Spring Data JPA Repository]
    RP --> EN[JPA Entities]
    EN --> DB[(MySQL)]

    SEC[Security Filter and JWT Provider] --> C
    EX[Global Exception Handler] --> C
    WS[WebSocket Controller and Service] --> SV
```

- **Controller layer** accepts HTTP requests, validates DTO input, invokes services, and returns response DTOs.
- **DTO layer** isolates API contracts from Hibernate entities and prevents accidental exposure of internal fields.
- **Service layer** contains business rules and transaction boundaries.
- **Repository layer** uses Spring Data JPA for persistence operations.
- **Entity layer** models persisted data; entities must not be returned directly by REST controllers.
- **Security layer** uses Spring Security, JWT validation, password hashing, and role authorization.
- **Exception handling** is centralized in a global exception handler.
- **WebSocket layer** sends real-time updates through a broker while preserving REST APIs as the source of booking truth.

Constructor-based dependency injection is preferred because it makes dependencies explicit, supports immutability, and simplifies unit testing.

## MySQL Database Architecture

MySQL is the system of record for users, roles, doctors, appointments, and queues.

Planned high-level entities include:

- `users`
- `roles`
- `patients`
- `doctors`
- `departments`
- `appointments`
- `queue_entries`
- `notifications`

Details are maintained in [database-design.md](database-design.md).

JPA/Hibernate will manage object-relational mapping. Unique constraints, foreign keys, indexes, and transaction boundaries must protect appointment and queue consistency. Schema migrations may use a migration tool after the first database design is stabilized.

## Roles and Authorization

```mermaid
flowchart TD
    U[Authenticated User] -->|JWT role claim| SEC[Spring Security]
    SEC --> PAT[Patient APIs]
    SEC --> DOC[Doctor APIs]
    SEC --> ADM[Admin APIs]

    ADM --> MANAGE[Users, Doctors and Departments]
    DOC --> CLINICAL[Schedule and Queue Operations]
    PAT --> OWN[Profile and Own Appointments]
```

- **Patient** may register, maintain a profile, view doctors, book or cancel eligible appointments, and view personal queue status.
- **Doctor** may view assigned schedules, appointment details, and queue entries, and update consultation status where authorized.
- **Admin** may manage users, roles, doctors, departments, schedules, and operational queue configuration.

Authorization is enforced server-side. Frontend route protection is a usability feature and must not be treated as security.

## JWT Authentication Flow

```mermaid
sequenceDiagram
    participant U as React User
    participant F as React Frontend
    participant B as Spring Boot API
    participant DB as MySQL

    U->>F: Submit login credentials
    F->>B: POST /api/auth/login
    B->>DB: Validate user and password hash
    DB-->>B: User and roles
    B-->>F: Signed JWT access token
    F->>F: Store token according to security policy
    F->>B: API request with Authorization: Bearer <JWT>
    B->>B: Validate signature, expiration and roles
    B-->>F: Authorized response or 401/403
```

The access token should contain a subject and roles or authorities, but secrets and passwords must never be placed in JWT payloads. A refresh-token strategy may be added later if required. Storage policy must balance XSS and other security risks; finalized implementation will use an explicit, reviewed approach.

## Appointment Booking Workflow

```mermaid
sequenceDiagram
    actor P as Patient
    participant F as React
    participant B as Spring Boot
    participant DB as MySQL

    P->>F: Select department, doctor and date
    F->>B: GET available schedule and slots
    B->>DB: Read doctor schedule and existing appointments
    DB-->>B: Available or unavailable slots
    B-->>F: Slot DTO list
    P->>F: Confirm a slot
    F->>B: POST appointment request
    B->>DB: Transaction: validate and reserve slot
    DB-->>B: Appointment and initial queue status
    B-->>F: Appointment confirmation DTO
    B-->>F: WebSocket queue or appointment update
```

The booking service must validate ownership, role, doctor availability, slot conflicts, duplicate bookings, and applicable hospital policies. Database constraints and transactional locking should prevent concurrent double-booking.

## Smart Queue Management Workflow

```mermaid
flowchart TD
    S[Eligible Confirmed Appointment] --> C[Create Queue Entry]
    C --> E[Assign Queue Number and Initial Status]
    E --> D[Doctor Dashboard]
    E --> P[Patient Queue View]
    D -->|Check-in or next patient| U[Update Queue Status]
    U --> DB[(MySQL)]
    DB --> WS[WebSocket Broadcast]
    WS --> P
    WS --> D
```

Queue entries are persisted against appointments and are created atomically on patient check-in. Queue numbers are permanent per doctor and UTC appointment date; active position is recalculated from emergency priority, check-in time, and queue number. WebSocket messages are sanitized notifications sent after commit; MySQL remains the source of truth. Emergency priority is assigned by the patient's doctor only and is not determined by AI.

## WebSocket Communication

The Spring Boot application exposes `/ws` using STOMP as a real-time transport.

- The STOMP `CONNECT` frame must carry the existing JWT in the native `Authorization` header.
- Patients may subscribe only to `/user/queue/my`; doctors may subscribe only to `/topic/queues/{theirDoctorId}`. Admins may monitor doctor queue topics with sanitized messages.
- Inbound subscriptions are authorized server-side; client `SEND` frames cannot mutate queues.
- REST endpoints perform mutations and create audit or domain events.
- A transaction-bound listener publishes the resulting state only after database commit.
- Clients resynchronize with REST endpoints after reconnecting or if an update is missed.
- The current simple broker is in-memory and suited to a single application instance; horizontal scaling may require an external message broker later.

## Optional Python AI Microservice

The AI component is optional and will not be part of the core Spring Boot application.

```mermaid
flowchart LR
    B[Spring Boot API] -->|Optional feature call| AI[Python AI Service]
    AI -->|Prediction or suggestion| B
    B -->|Normal REST or WebSocket response| F[React Frontend]
    AI -. unavailable .-> F2[Core REST Workflow]
```

Permitted responsibilities, subject to later approval, may include queue delay estimation or administrative recommendations. The AI service must not be used as the only authority for bookings or queue mutations.

- Core appointment and queue operations must work without AI.
- AI failures must be isolated and handled with a safe fallback.
- Secrets and paid API credentials must not be committed or exposed.
- No paid AI API is required for the initial application.
- AI-related endpoints and data contracts must be documented before implementation.

## Frontend and Backend Communication

```mermaid
sequenceDiagram
    participant F as React
    participant S as Spring Security
    participant C as REST Controller
    participant SV as Service
    participant DB as MySQL

    F->>S: HTTP request + JWT
    S->>C: Authenticated request
    C->>SV: Validated DTO
    SV->>DB: Transactional operation
    DB-->>SV: Persisted result
    SV-->>C: Domain result
    C-->>F: Response DTO or error
```

REST communication will use JSON and conventional HTTP methods and status codes. Validation errors and application exceptions must use a consistent response shape through global exception handling. CORS must allow only approved frontend origins.

## Key Architectural Decisions

1. Keep the core application independent of AI to preserve availability.
2. Use DTOs to decouple API contracts from persistence models.
3. Use Spring Security and JWT for authentication and server-side authorization.
4. Use MySQL for durable bookings and queue state.
5. Use WebSockets only for notifications and real-time UI updates.
6. Preserve REST endpoints as the recoverable source of truth.
7. Use constructor-based dependency injection and testable service boundaries.
8. Keep configuration and secrets outside source control through environment variables.
