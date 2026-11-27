# SmartCare Backend

The backend foundation uses Java 21, Spring Boot 3, and Maven. It currently exposes only an unauthenticated health endpoint; domain features and authentication have not been implemented.

## Prerequisites

- Java 21 for the project development environment. The Maven compiler targets Java 17 bytecode and APIs, so the application remains compatible with Java 17 runtimes.
- Maven 3.9 or newer.
- MySQL running locally if launching the application. By default, the application connects to `jdbc:mysql://localhost:3306/smartcare`.
- A MySQL account with access to the `smartcare` database. The default database name and username can be overridden with environment variables.

The application does not create database tables or configure Hibernate schema generation. No tables are currently required by the health endpoint.

## Build and Test

From the repository root, run:

```powershell
cd backend
mvn clean verify
```

The test suite includes an MVC test for the health endpoint and does not require a running MySQL server.

## Run the Application

Configure database connection values in PowerShell. Use credentials appropriate for your local MySQL installation:

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/smartcare?createDatabaseIfNotExist=true&serverTimezone=UTC"
$env:DB_USERNAME = "your_mysql_username"
$env:DB_PASSWORD = Read-Host "MySQL password"
mvn spring-boot:run
```

The application listens on port `8080` by default. Override it with `SERVER_PORT` if needed. The database URL, username, and password can also be supplied via `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD`. Avoid committing credentials to source control.

## Test the Health Endpoint

With the application running, use another terminal:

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

Only `/api/health` is permitted by the initial security configuration. Other routes are denied until the authentication and authorization module is implemented.
