# SmartCare Backend

The backend uses Java 21, Spring Boot 3, and Maven. It currently exposes an unauthenticated health endpoint; domain features and authentication have not been implemented.

## Prerequisites

- Java 17 or newer. The Maven compiler targets Java 17 bytecode and APIs.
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

## Hibernate Development Settings

Schema generation is set to `none` because the project has no domain entities or migrations yet; this avoids unexpected database changes. `validate` is not enabled. Hibernate SQL statements are logged at DEBUG level for development, without enabling bind-parameter logging that could expose values.
