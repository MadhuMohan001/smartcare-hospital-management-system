# SmartCare Database Design

## Overview

MySQL is proposed as the primary data store for SmartCare. This document describes the initial logical design and the queue-specific migration. Hibernate schema generation remains disabled; the Phase V migration is applied manually because no migration framework is configured.

The database must preserve relationships between users, doctors, appointments, schedules, and queue entries. User roles are stored as a fixed enum on each user. Critical operations should use transactions and constraints to prevent inconsistent or duplicate state.

## Core Entity Relationship

```mermaid
erDiagram
    USER ||--o| PATIENT : has
    USER ||--o| DOCTOR : has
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
        varchar role
        boolean enabled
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
        bigint doctor_id FK
        bigint patient_id FK
        date queue_date
        int queue_number
        varchar status
        int priority
        datetime checked_in_at
        datetime called_at
        datetime started_at
        datetime completed_at
    }

    QUEUE_PRIORITY_AUDIT {
        bigint id PK
        bigint queue_entry_id FK
        int previous_priority
        int new_priority
        bigint changed_by_user_id FK
        datetime changed_at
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

The `users.role` column stores one of the fixed `UserRole` values as a string: `ROLE_PATIENT`, `ROLE_DOCTOR`, or `ROLE_ADMIN`. Roles are not stored in a separate table or join table in the current implementation. Adding configurable roles later would require a schema and authorization-model change.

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

Stores a persisted queue record for an appointment. The unique appointment relationship prevents a second entry for the same appointment. `queue_date` is copied from the appointment date and is stored explicitly so MySQL can enforce a unique `(doctor_id, queue_date, queue_number)` key.

Recommended queue states include:

- `WAITING`
- `CHECKED_IN`
- `CALLED`
- `IN_PROGRESS`
- `COMPLETED`
- `CANCELLED`

Queue state must remain consistent with the related appointment state. State transitions are service-controlled and use row locks. Queue numbers are permanent for a doctor/date and are not reused after cancellation or completion. Current position is calculated dynamically from active statuses in priority, check-in-time, and queue-number order.

### `queue_priority_audits`

Stores each emergency-priority change with the queue entry, previous/new value, authenticated doctor user, and UTC timestamp. Only the assigned doctor can change priority; the integer values are `0` (normal) and `1` (emergency).

### `notifications`

Stores notification records for future delivery through WebSocket, email, or another channel.

Delivery status and retry behavior should be documented when notification implementation begins.

## Design Constraints

- Use foreign keys for major relationships.
- Use unique constraints where logical identity must be unique.
- Add indexes for appointment date, doctor, patient, queue date/status/priority, and frequently filtered schedule fields.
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

A queue entry is created atomically when its patient checks in on the appointment's UTC calendar date. Queue numbers are assigned as `MAX(queue_number) + 1` while holding a pessimistic lock on the doctor row, and a database unique constraint guards doctor/date/number. This may leave gaps after cancellations; numbers remain permanent and are never reused. Positions are one-based ranks over active entries and do not count `COMPLETED` or `CANCELLED` entries.

## Migration and Environment Strategy

- Apply [V5__queue_management.sql](../../database/migrations/V5__queue_management.sql) manually after a backup. It backfills queue dates from appointments and adds the queue indexes, unique key, start timestamp, and priority audit table. Review the duplicate-number query and resolve any results before the unique key is created.
- This manual script is not tracked or applied by Flyway/Liquibase; there is no migration framework configured.
- Database names and credentials must be supplied through environment variables.
- Seed data must avoid real credentials and patient data.
- Production backups, restore procedures, and role-based database access must be configured outside application source code.
