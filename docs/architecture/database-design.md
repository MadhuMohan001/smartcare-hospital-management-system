# SmartCare Database Design

## Overview

MySQL is proposed as the primary data store for SmartCare. This document describes the initial logical design; schemas and migrations have not yet been implemented.

The database must preserve relationships between users, roles, doctors, appointments, schedules, and queue entries. Critical operations should use transactions and constraints to prevent inconsistent or duplicate state.

## Core Entity Relationship

```mermaid
erDiagram
    USER ||--o| PATIENT : has
    USER ||--o| DOCTOR : has
    USER }o--o{ ROLE : assigned
    DEPARTMENT ||--o{ DOCTOR : employs
    DOCTOR ||--o{ DOCTOR_SCHEDULE : defines
    PATIENT ||--o{ APPOINTMENT : creates
    DOCTOR ||--o{ APPOINTMENT : receives
    APPOINTMENT ||--o| QUEUE_ENTRY : creates
    USER ||--o{ NOTIFICATION : receives

    USER {
        bigint id PK
        varchar email UK
        varchar password_hash
        varchar full_name
        boolean enabled
    }

    ROLE {
        bigint id PK
        varchar name UK
    }

    PATIENT {
        bigint id PK
        bigint user_id FK
        varchar phone
        date date_of_birth
    }

    DOCTOR {
        bigint id PK
        bigint user_id FK
        bigint department_id FK
        varchar specialization
    }

    DEPARTMENT {
        bigint id PK
        varchar name UK
        boolean active
    }

    DOCTOR_SCHEDULE {
        bigint id PK
        bigint doctor_id FK
        date schedule_date
        time start_time
        time end_time
        int slot_duration_minutes
    }

    APPOINTMENT {
        bigint id PK
        bigint patient_id FK
        bigint doctor_id FK
        datetime start_time
        datetime end_time
        varchar status
        varchar token
    }

    QUEUE_ENTRY {
        bigint id PK
        bigint appointment_id FK
        int queue_number
        varchar status
        datetime checked_in_at
        datetime called_at
        datetime completed_at
    }

    NOTIFICATION {
        bigint id PK
        bigint user_id FK
        varchar channel
        varchar message
        varchar status
    }
```

## Planned Tables

### `users`

Stores authentication and common account information.

- Primary key: `id`
- Unique key: `email`
- Password values are represented only by secure password hashes.
- Account state may include enabled or locked flags.

### `roles`

Stores role names such as `PATIENT`, `DOCTOR`, and `ADMIN`.

Roles must be assigned in a separate join table or managed with a JPA relationship. JWT authorities derive from server-side role data or signed role claims that are still verified by Spring Security.

### `patients`

Stores patient-specific profile data associated one-to-one with a user.

Sensitive health or medical details must not be stored unless the feature requirements and security design explicitly justify it.

### `doctors`

Stores doctor-specific profile data and department association.

Doctor availability is derived from schedules and existing appointment records.

### `departments`

Stores hospital departments and their active status.

### `doctor_schedules`

Stores the periods in which a doctor can accept appointments.

Schedule records can define one or more appointment slots based on the configured slot duration.

### `appointments`

Stores a patient's appointment with a doctor.

Recommended appointment states include:

- `PENDING`
- `CONFIRMED`
- `CHECKED_IN`
- `IN_CONSULTATION`
- `COMPLETED`
- `CANCELLED`
- `NO_SHOW`

The exact enum values are to be confirmed during implementation.

### `queue_entries`

Stores a persisted queue record for an appointment.

Recommended queue states include:

- `WAITING`
- `CHECKED_IN`
- `CALLED`
- `IN_PROGRESS`
- `COMPLETED`
- `CANCELLED`

Queue state must remain consistent with the related appointment state. State transitions should be service-controlled.

### `notifications`

Stores notification records for future delivery through WebSocket, email, or another channel.

Delivery status and retry behavior should be documented when notification implementation begins.

## Design Constraints

- Use foreign keys for major relationships.
- Use unique constraints where logical identity must be unique.
- Add indexes for appointment date, doctor, patient, queue status, and frequently filtered schedule fields.
- Use optimistic locking or transaction isolation to prevent concurrent appointment conflicts.
- Use enum checks or application validation while preserving an explicit database representation.
- Use UTC for timestamps or document one consistent timezone policy.
- Apply soft deletion only when audit or historical requirements justify it.
- Never store plaintext passwords or secrets.
- Store configuration credentials outside the database source code.

## Appointment Consistency

Concurrent booking requests for the same slot require database-level protection. The implementation should use a transaction and one of:

- a unique constraint on an appointment slot key,
- a pessimistic lock on the schedule or relevant slot record,
- or another database-compatible concurrency strategy validated under load.

A queue entry should be created only when the relevant appointment reaches a state defined by the booking workflow. Queue numbers must be assigned without gaps or duplicates within the configured doctor and queue scope.

## Migration and Environment Strategy

- Initial development may use Hibernate schema generation, but production readiness requires versioned migrations.
- Database names and credentials must be supplied through environment variables.
- Seed data must avoid real credentials and patient data.
- Production backups, restore procedures, and role-based database access must be configured outside application source code.
