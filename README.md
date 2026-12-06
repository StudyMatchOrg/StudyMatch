# StudyMatch

**Adaptive student group formation.** Group project for the Software Quality course
(Qualidade de Software) at Universidade Portucalense.

## Product context

University students work in groups many times during their degree. These groups are
usually formed randomly, by friendship or by availability, which ignores what each
student has learned and where their strengths are.

StudyMatch builds a profile of each student from their academic history (course units,
grades and the competencies those course units develop) and uses those profiles to form
balanced groups of complementary students automatically, explaining why each group works.
Two design problems are central to the product:

- **Cold start:** how to represent a student who has little or no academic history yet.
- **Matching:** how to use academic history and competencies to form groups.

## Repository structure

```
StudyMatch/
├── backend/    Spring Boot REST API (Java 21, Maven)
├── frontend/   React application (Vite)
├── docs/       Project documentation (design, quality reports)
└── quality/    Postman collection and JMeter test plan
```

The latest release is **v1.0.0**; see the [CHANGELOG](CHANGELOG.md) and the
[release notes](docs/release-notes-v1.0.0.md).

## Documentation

| Document | Contents |
|---|---|
| [Technology stack](docs/technology-stack.md) | Chosen technologies and why. |
| [Architecture](docs/architecture/architecture.md) | Components, layers, communication, persistence and main decisions. |
| [Use cases](docs/use-cases.md) | Actors and use-case model, including the team's own proposals. |
| [Domain model](docs/initial-domain-model.md) | Domain concepts, relationships and constraints. |
| [Sprint 2 design](docs/sprint-2-design.md) | Student profile rule, cold-start strategy, CSV import and their justification. |
| [Sprint 3 design](docs/sprint-3-design.md) | Projects, the matching strategy and the group rules, login and security, and their justification. |
| [Corrections and calendar](docs/sprint-3-corrections-and-calendar.md) | Permissions per course unit, calculated status, unique names, safe deletions and the assessment calendar, and their justification. |
| [API tests (Postman)](docs/quality/postman.md) | The Postman collection: the brief's 5 tests, security and corrections checks, 106 assertions, and the results. |
| [Performance (JMeter)](docs/quality/performance.md) | Baseline and load tests of group generation, and their interpretation. |
| [Quality metrics (JaCoCo, SonarQube)](docs/quality/metrics.md) | Coverage, complexity, duplication, maintainability issues, the team's own metric and the quality summary. |
| [Security (OWASP ZAP)](docs/quality/security.md) | The ZAP scan, the analysis of its alerts and the manual security tests. |
| [Improvements](docs/quality/improvements.md) | The two improvements (maintainability and performance): problem, evidence, change and verification. |
| [Conventions and workflow](docs/conventions.md) | Coding conventions, Git workflow, Pull Request rules and Definition of Done. |

## Prerequisites

| Tool | Version | Notes |
|---|---|---|
| JDK | 21 | e.g. [Eclipse Temurin](https://adoptium.net/). Set `JAVA_HOME`. |
| Node.js | 22 LTS | Includes npm. |
| MySQL | 8.x | Only needed to run the application. The tests use an in-memory database. |

Maven does not need to be installed: the backend includes the Maven Wrapper (`mvnw`).

## Setup

### 1. Create the database

Connect to MySQL as an administrator and run:

```sql
CREATE DATABASE studymatch;
CREATE USER 'studymatch'@'localhost' IDENTIFIED BY 'studymatch';
GRANT ALL PRIVILEGES ON studymatch.* TO 'studymatch'@'localhost';
```

Then create the file `backend/.env` with the credentials (it is ignored by Git, so your
password is never committed):

```properties
DB_USER=studymatch
DB_PASSWORD=studymatch
```

The same values can be given as environment variables instead. `DB_URL` can also be set
if MySQL does not run on `localhost:3306`. The tables are created automatically when the
backend starts.

Outside development, also set `JWT_SECRET` (at least 32 characters) in the same file or as an
environment variable. It signs the login tokens; the development default must not be used in
production.

> **Upgrading from Sprint 1?** The tables changed (a student now has a degree), so
> recreate the database once: `DROP DATABASE studymatch; CREATE DATABASE studymatch;`

### 2. Build, test and run the backend

```bash
cd backend
./mvnw clean test package
java -jar target/studymatch-1.0.0.jar
```

`./mvnw spring-boot:run` also starts it, without building the jar first.

On Windows (PowerShell or cmd) use `mvnw.cmd` instead of `./mvnw`.
The API is available at <http://localhost:8080/api>. Check it with
<http://localhost:8080/api/health>.

### 3. Run the frontend

```bash
cd frontend
npm install
npm run dev
```

Open <http://localhost:5173>. The development server forwards `/api` requests to the
backend, so the backend must be running.

## Using the application

Log in with one of the demo accounts (development only):

| Username | Password | Role |
|---|---|---|
| `admin` | `admin123` | Administrator: everything, plus accounts, degrees, course units, the competency catalogue and students. |
| `teacher` | `teacher123` | Teacher: owner of the demo project; in charge of AED, BD and QS, and also teaches IP. |
| `teacher2` | `teacher123` | Teacher: in charge of IP, POO, MD, ES and RC, and also teaches AED; cannot see the first teacher's projects. |

| Page | What you can do |
|---|---|
| **Home** | The next five assessments of the course units you teach. |
| **Calendar** | Month, week, day and agenda views of the assessments: create one by clicking a day or a free time, drag it to another day or time, change its duration, filter and search. Assessments of the same degree cannot overlap. Upcoming assessments and history on the side. |
| **Students** | Search and filter students (name, degree, year, course unit, competency level, students without grades); admins also add students. |
| **Student page** | See the academic history (the status is calculated from the final grade), give an initial assessment (cold start) and see the competency profile. Click a competency to see the evidence behind its score. The teacher in charge of a course unit sets, changes and deletes its grades; admins also add or remove course units and edit or delete the student. |
| **Projects** | Create a project: its students (or load the ones enrolled in a course unit), the group size and the competencies that matter. Generate groups, see why the students were grouped together, consult earlier generations and export them as CSV. Delete a project that has no saved groups. |
| **Competencies** | See the competencies and how much each course unit develops them. The teacher in charge of a course unit changes its weights; admins also create, edit and delete competencies. |
| **Import** (admin) | Import academic history from a CSV file. A sample file is available on the page. |
| **Structure** (admin) | Create, edit and delete degrees and course units, filter the course units, and choose who teaches each one. |
| **Accounts** (admin) | Create, edit and delete administrator and teacher accounts. |

On startup the backend adds **demo data** if it is missing: the demo accounts, degrees,
course units, competencies, the Sprint 2 students (Diogo and Ana with grades, Bruno with only
a teacher assessment, Carla with nothing), 22 more students who with Ana are the 23 students
enrolled in AED in 2026/2027, the project "AED 2026/27 – Project groups" (23 students in
groups of 5 give 5 + 5 + 5 + 4 + 4) and the teachers of the demo course units. Changes made in the
application are kept. To start with an empty database, set `DEMO_DATA=false`.

## Build and test

| Command | Run from | What it does |
|---|---|---|
| `./mvnw test` | `backend/` | Runs the unit and integration tests. |
| `./mvnw clean test package` | `backend/` | Builds from scratch, runs the tests and builds the jar in `target/`. |
| `./mvnw verify` | `backend/` | Also writes a coverage report to `target/site/jacoco/index.html`. |
| `npm run lint` | `frontend/` | Checks the frontend code with oxlint. |
| `npm run build` | `frontend/` | Builds the production frontend into `dist/`. |

GitHub Actions runs the backend build with tests, and the frontend lint and build, on
every Pull Request that changes them.

The API tests (Postman), performance tests (JMeter), static analysis (SonarQube) and the
security scan (OWASP ZAP) are run against the running application; how to run each one is
described in [docs/quality](docs/quality/).

## Team workflow

Work follows **Issue → Branch → Implementation → Pull Request → Review → Merge**.
Branch naming, Pull Request rules and the Definition of Done are described in
[docs/conventions.md](docs/conventions.md).
