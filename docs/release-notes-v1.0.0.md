# StudyMatch v1.0.0 – Release notes

**Release date:** 6 December 2026. Final release of the Software Quality project
(Qualidade de Software, Universidade Portucalense).

StudyMatch forms balanced groups of complementary students from their academic profiles, and
explains why each group works.

## Implemented functionality

- **Accounts and login** with two roles. Administrators manage accounts, degrees, course units
  (and who teaches them), the competency catalogue and students; teachers manage initial
  assessments, their own projects and the calendar of the course units they teach. The teacher in
  charge of a course unit also changes its grades and competency weights.
- **Students and academic history:** several attempts per course unit, a status always
  calculated from the final grade and a semester taken from the course unit, CSV import with a
  per-line error report, search and filters.
- **Competency profiles** calculated from the grades, with a confidence and the evidence behind
  every score, and a **cold-start strategy** based on teacher assessments.
- **Projects:** of a course unit the teacher teaches, with the students enrolled in it that
  year, a group size chosen by the teacher, and the competencies that matter, with their
  importance.
- **Automatic group formation:** balanced, complementary groups whose weakest group is as strong
  as possible, compared with random groups; every student placed exactly once; group sizes that
  differ by at most one. Generations are saved, can be consulted later and exported as CSV.
- **Assessment calendar:** month, week, day and agenda views, drag and drop, no overlapping
  assessments within a degree, upcoming assessments and history, and the next five on the home
  page.
- **Administration:** degrees, course units, competencies and accounts can be edited and deleted;
  nothing still in use is deleted. Codes and names are unique; course units can be filtered.

## Relevant improvements in this release

- Every request needs a login, and teachers cannot see each other's projects. Rules that depend
  on the course unit (its teacher in charge) are checked in the backend against the data stored
  in the database.
- Deleting a grade works again: confirmations no longer depend on browser dialogs, which can be
  blocked without any message.
- Continuous integration was restored, and 7 lost regression tests were brought back.
- A defect in reading saved groups was found before release and fixed, with a regression test.
- **Maintainability (#88):** every finding of SonarQube Cloud was fixed. Issues went from 18 to 0,
  technical debt from 70 minutes to 0, the ratings are A/A/A and the quality gate passes.
- **Performance (#89):** generated groups are written to the database in batches. A generation
  sends 48 SQL statements instead of 66, and under load (25 users) its p95 went from 35.5 ms to
  25.5 ms on the same computer, with no errors.
- **Quality in numbers:** 339 JUnit tests (97 in Sprint 2), 106 Postman assertions, 97.8% line and
  87.4% branch coverage, 0% duplication, no high-risk ZAP alerts. Details in
  [docs/quality](quality/).

## Known limitations

- The login token is kept in the browser's `sessionStorage`; there is no limit on login
  attempts; the application must be served over HTTPS in production.
- The demo accounts have public passwords. Outside development, start with `DEMO_DATA=false`
  and set a private `JWT_SECRET`.
- The database schema is created by Hibernate (`ddl-auto=update`), not by versioned migrations.
- Teachers cannot yet add their own constraints (e.g. keep two students apart) or adjust groups
  by hand after generation.
- The calendar has no recurring assessments or notifications. Dragging assessments needs a mouse;
  on touch screens the form is used instead.
- A project whose groups were generated cannot be deleted, so that its groups stay consultable.
- The frontend's security headers (Content Security Policy, anti-clickjacking) have to be set by
  the web server that serves the built frontend; the development server doesn't send them (ZAP
  report).
- When groups are saved, the member rows are still inserted one by one, because their ids come
  from MySQL's `AUTO_INCREMENT`. Changing that needs versioned migrations (see above).
- `CalendarPage.jsx` is the most complex component (cyclomatic complexity 108); moving its
  drag-and-drop into a separate hook is the first refactoring to do next.

## How to run

Prerequisites: JDK 21, Node.js 22 and MySQL 8.

1. Create the database and `backend/.env` as described in the README.
2. Backend: `cd backend`, `./mvnw clean test package`, `java -jar target/studymatch-1.0.0.jar`.
3. Frontend: `cd frontend`, `npm install`, `npm run dev`, then open <http://localhost:5173>.
4. Log in with a demo account (`teacher` / `teacher123` or `admin` / `admin123`).

The decisions behind the permissions, the calculated status, unique names, deletions and the
calendar are in [sprint-3-corrections-and-calendar.md](sprint-3-corrections-and-calendar.md).

The full instructions are in the [README](../README.md); the changes since the first sprint are
in the [CHANGELOG](../CHANGELOG.md).
