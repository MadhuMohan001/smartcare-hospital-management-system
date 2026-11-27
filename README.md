# SmartCare - Hospital Appointment and Queue Management System

SmartCare is a full-stack hospital appointment and intelligent queue management system built to connect patients, doctors, and hospital staff. The platform will provide appointment workflows, queue visibility, role-based access, real-time updates, and later AI-assisted capabilities.

## Repository Structure

```text
smartcare-hospital-management-system/
|-- backend/      Java 21 and Spring Boot REST API
|-- frontend/     React patient and staff web interface
|-- database/     Database scripts, migrations, and schema documentation
|-- ai-service/   Future AI integration service; no paid AI APIs currently
|-- docs/         Architecture, API, and documentation assets
|   |-- architecture/
|   |-- api/
|   `-- screenshots/
|-- .github/      GitHub and Copilot repository configuration
|   `-- copilot-instructions.md
|-- .gitignore    Files excluded from Git
`-- README.md     Project overview and repository guide
```

## Folder Purposes

- **backend/** - Contains the Java 21, Spring Boot 3, Maven, Spring Security, JWT, JPA, Hibernate, WebSocket, and MySQL application.
- **frontend/** - Contains the React, JavaScript, Axios, React Router, HTML, and CSS user interface.
- **database/** - Contains MySQL schema files, seed data, migration scripts, and database setup documentation.
- **ai-service/** - Reserved for future AI functionality. It will remain empty until the Java full-stack application is complete and no paid AI API integration is planned.
- **docs/** - Stores project documentation and supporting assets.
- **docs/architecture/** - Stores system architecture, component diagrams, data flow documentation, and deployment designs.
- **docs/api/** - Stores API specifications, endpoint documentation, and Postman-related resources.
- **docs/screenshots/** - Stores application screenshots and demonstration images for the project portfolio.
- **.github/** - Stores repository automation and GitHub Copilot instructions.
- **.github/copilot-instructions.md** - Records the project's development standards and architectural requirements.
- **.gitignore** - Prevents generated files, dependencies, environment files, secrets, logs, and editor-specific files from being committed.
- **README.md** - Provides the project summary and repository navigation guide.