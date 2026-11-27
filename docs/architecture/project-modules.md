# SmartCare Project Modules

## Backend Modules

The backend is planned as a Spring Boot Maven application organized by application feature and shared infrastructure.

```mermaid
flowchart TD
    APP[SmartCare Backend] --> AUTH[Auth Module]
    APP --> USER[User Module]
    APP --> APPT[Appointment Module]
    APP --> QUEUE[Queue Module]
    APP --> DOC[Doctor Module]
    APP --> PAT[Patient Module]
    APP --> ADM[Admin Module]
    APP --> WS[WebSocket Module]
    APP --> AI[Optional AI Client]
```

### Authentication and Security

- Registration and login endpoints.
- Password hashing.
- JWT creation and validation.
- Role-based authorization.
- Global authentication and access-denied handling.
- Security configuration and CORS policy.

Authentication implementation must distinguish authentication from authorization and enforce both on the server.

### Patient Module

- Patient profile management.
- Doctor and department discovery.
- Appointment booking and cancellation.
- Personal appointment history.
- Personal queue status.

### Doctor Module

- Doctor profile and schedule management.
- Assigned appointment review.
- Queue status updates.
- Consultation status transitions.

### Admin Module

- User and role management.
- Department management.
- Doctor profile and schedule management.
- Operational configuration.
- Administrative reporting, when defined.

### Appointment Module

- Schedule lookup.
- Slot availability.
- Transactional booking.
- Cancellation and rescheduling rules.
- Conflict prevention.
- Appointment state transitions.

### Queue Module

- Queue entry creation.
- Queue numbering.
- Check-in, call, and completion transitions.
- Persisted queue status.
- Real-time updates through WebSocket.
- Service-level AI fallback remains independent of core queue behavior.

### Notification Module

- Domain event creation.
- WebSocket notification delivery.
- Notification persistence and future channel integration.

The notification module may be introduced after core appointment and queue workflows are stable.

### Optional AI Client Module

- Calls the Python AI microservice only for explicitly supported optional features.
- Uses timeouts and fallback behavior.
- Does not create or cancel appointments.
- Does not determine authoritative queue mutations.
- Does not require a paid API.

## Frontend Modules

```mermaid
flowchart TD
    F[React Application] --> ROUTES[Routing and Route Guards]
    F --> AUTH[Authentication UI]
    F --> PAT[Patient Feature]
    F --> DOC[Doctor Feature]
    F --> ADM[Admin Feature]
    F --> API[Axios API Layer]
    F --> REAL[WebSocket Client]
    F --> SHARE[Shared Components]
```

### Authentication

- Login and registration views.
- JWT session handling.
- Logout and unauthorized-session behavior.
- Frontend route guards.

### Patient Feature

- Search and view doctor availability.
- Book, reschedule, or cancel appointments.
- View appointment history.
- Subscribe to personal queue updates.

### Doctor Feature

- Review schedules and appointments.
- View queues.
- Update authorized consultation statuses.

### Admin Feature

- Manage users and roles.
- Manage doctors and departments.
- Review operational schedules and queue configurations.

### Shared Frontend Infrastructure

- Axios configuration and JWT attachment.
- Standard API error handling.
- Loading and empty-state components.
- Validation and reusable form controls.
- Environment-based backend URLs.

Frontend route protection improves user experience but is not the final authorization boundary.

## Database Module

- MySQL schema and migrations.
- JPA entity mappings.
- Seed data for local development.
- Constraints and indexes.
- Backup and restore documentation.

Database scripts and migrations must remain separate from Java application source code.

## Documentation Module

- Architecture documentation.
- API specifications.
- Database design.
- Configuration instructions.
- Screenshots and portfolio demonstrations.

## Optional AI Microservice Module

The optional Python service is planned to remain independent of the core Java application.

```mermaid
flowchart LR
    S[Spring Boot AI Client] -->|HTTP| PY[Python AI Microservice]
    PY -->|Suggestion or estimate| S
    S -->|Store or return core result| DB[(MySQL)]
```

Possible uses should be limited until requirements are confirmed:

- appointment delay estimation,
- queue wait-time assistance,
- operational recommendations,
- other non-authoritative suggestions.

The AI service must support timeout, fallback, logging, and health checks. A paid AI provider is not required.

## Planned Implementation Order

Implementation should proceed one module at a time:

1. Backend foundation and configuration.
2. Database and core entities.
3. Authentication and role management.
4. Patient and doctor modules.
5. Appointment booking.
6. Smart queue management.
7. WebSocket real-time updates.
8. React authentication and role interfaces.
9. React appointment and queue workflows.
10. Docker and deployment documentation.
11. Testing and API documentation.
12. Optional AI integration only after the core application works.

This order is a development recommendation, not evidence that any module is implemented.
