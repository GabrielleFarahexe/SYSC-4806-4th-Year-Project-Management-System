# Fourth-Year Project Management System

A web-based project management platform designed to support the fourth-year engineering project process at Carleton University.

The system provides a centralized platform for students, professors, and project coordinators to manage project topics, student applications, oral presentations, and final report submissions.

## Links

| | |
|---|---|
| **Live App (Azure)** | https://4th-year-project-management-system-fah0egb5fwewbbb6.mexicocentral-01.azurewebsites.net |
| **Kanban Board** | https://github.com/users/GabrielleFarahexe/projects/1 |

## Demo Logins
| Username | Password | Role | Lands on |
|---|---|---|---|
| student | student123 | Student | /student/dashboard |
| professor | professor123 | Professor | /professor |
| coordinator | coordinator123 | Coordinator | /coordinator/dashboard |
| admin | group20demo | All roles | /coordinator/dashboard |

Opening the site goes to the login page. Each role only sees its own page/dashboard.

## Current Status (Milestone 3 – Final Demo)
**Completed**
- Role-based login, with users stored in the database and student logins linked to `Student` records (#54)
- Students browse and search projects, apply with capacity limits, and see their project on the dashboard
- Professors add, edit, archive, restore and delete their own projects, and accept or reject applications (#62)
- Coordinator dashboard shows students without a project
- Presentation availability for students and professors
- PostgreSQL on Azure, so data persists across restarts (#47)
- CI on every PR, 2 required approvals to merge, deployed to Azure

**In review**
- Presentation room allocation and scheduling (#61)
- Coordinator reminders for students without a project (#58)
- Final report submission with a coordinator-set deadline (#63)

## Sprint 3 Responsibilities
| Feature | Owner |
|---|---|
| Students apply to a project with capacity limits | Gabrielle |
| Store users in the database and link student logins to `Student` records | Gabrielle |
| Presentation room allocation and scheduling | Jordan |
| Professors manage projects and accept or reject applications | Aryan |
| Coordinator reminders for students without a project | Jumana |
| Move to PostgreSQL so data persists on Azure | Matthew |
| Final report submission with a coordinator-set deadline | Jumana & Matthew |

## Team Members

| Name | GitHub Username |
|---|---|
| Gabrielle Farah | [@GabrielleFarahexe](https://github.com/GabrielleFarahexe) |
| Jumana Mahmoud | [@JumanaAmrM](https://github.com/JumanaAmrM) |
| Matthew Gibeault | [@EnderAres183](https://github.com/EnderAres183) |
| Jordan Grewal | [@gurpinderjgrewal](https://github.com/gurpinderjgrewal) |
| Aryan Singh | [@AryanK-Singh](https://github.com/AryanK-Singh) |

## UML Class Diagram

![UML Class Diagram](docs/UML.png)

## Demo Scheduling

The admin account can switch between Student, Professor, and Coordinator to try the scheduling workflow. It uses demo projects and bookings, so reserving a slot in the demo does not block a regular presentation.

## Database Schema

The full schema is in [`docs/schema.sql`](docs/schema.sql). Hibernate generates it from the JPA entities.

| Table | Entity | Contents |
|---|---|---|
| `project` | `Project` | Title, description, required students (1–10), status (`ACTIVE` / `ARCHIVED` / `DELETED`), created date, scheduled presentation weekday and hour |
| `project_program_restrictions` | `Project.programRestrictions` | Programs a project is limited to (none = open to all programs) |
| `students` | `Student` | Student number, name, email, whether they are assigned to a project |
| `application` | `Application` | A student's application to a project, with status (`PENDING` / `ACCEPTED` / `REJECTED`) |
| `app_users` | `AppUser` | Login accounts, password hashes and roles |
| `availability` | `Availability` | Presentation availability by project, participant role, weekday, and start hour |

To regenerate the file after changing an entity, run the app with the `schema` profile, then stop it once it has started:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=schema
```

## Project Overview

The Fourth-Year Project Management System aims to simplify and organize the administration of fourth-year engineering projects.

The application supports three main user roles:

- **Students:** Browse available project topics, apply to projects, provide presentation availability, and submit final reports.
- **Professors:** Create, manage, archive, and delete project topics.
- **Project Coordinators:** Monitor student project selections, send reminders, coordinate oral presentations, and manage submission deadlines.

## Features

- Project topic creation and management.
- Project descriptions, program restrictions, and student capacity.
- Student project browsing and application.
- Application capacity enforcement.
- Identification of students without assigned projects.
- Coordinator reminders for students without projects.
- Oral presentation availability management.
- Presentation room allocation and scheduling.
- Online final report submissions.
- Coordinator-defined submission deadlines and deadline enforcement.

## Technology Stack

The project is being developed using:

| Technology | Purpose |
|---|---|
| Java | Application development |
| Spring Boot | Application framework |
| Spring MVC | Web application architecture |
| Spring Data JPA | Database interaction |
| Maven | Dependency management and build automation |
| Thymeleaf | Server-side HTML rendering |
| H2 | Local development and test database |
| PostgreSQL | Production database on Azure |
| GitHub | Version control and collaboration |
| GitHub Actions | Continuous integration |
| Microsoft Azure | Application hosting |

## Getting Started

### Prerequisites

- Java JDK compatible with the project's Spring Boot version.
- Git.
- Maven (optional, as the repository includes the Maven Wrapper).

### Clone the Repository

```bash
git clone https://github.com/GabrielleFarahexe/SYSC-4806-4th-Year-Project-Management-System.git
cd SYSC-4806-4th-Year-Project-Management-System
```

### Build the Application

Windows:

```powershell
.\mvnw.cmd clean verify
```

macOS/Linux:

```bash
./mvnw clean verify
```

### Run the Application

Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

macOS/Linux:

```bash
./mvnw spring-boot:run
```

Once running, access the application at:

http://localhost:8080

## Development Process

Development was organized into three two-week sprints, each implementing and testing a portion of the system's functionality.

## Repository Structure

```text
SYSC-4806-4th-Year-Project-Management-System/
│
├── .mvn/
├── docs/
│   ├── UML.png
│   └── schema.sql
├── src/
│   ├── main/
│   │   ├── java/
│   │   └── resources/
│   └── test/
│
├── pom.xml
├── mvnw
├── mvnw.cmd
├── README.md
└── .gitignore
```

## Course Project

**Course:** SYSC 4806 – Software Engineering Project

**Institution:** Carleton University

**Project:** Fourth-Year Project Management System
