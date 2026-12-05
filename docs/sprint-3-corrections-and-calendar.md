# Sprint 3 Corrections and Assessment Calendar

This document explains the decisions behind the corrections made after the Sprint 3 review
(permissions per course unit, calculated statuses, unique codes and names, safe deletions,
filters) and behind the assessment calendar. The use cases are UC10, UC11, UC17 and UC18 in
[use-cases.md](use-cases.md); the rest of Sprint 3 is in [sprint-3-design.md](sprint-3-design.md).

## 1. Who may do what

A course unit now records who teaches it: its **teacher in charge** (*regente*, at most one) and
its other **teachers** (*docentes*). Only teacher accounts can be assigned (UC18, admin only).
The rules that depend on the course unit are checked in the backend by `CourseUnitAccess`,
against the logged-in account and the course unit stored in the database, never against an id
sent by the browser. The frontend only hides what would be refused.

| Operation | Admin | Teacher in charge of the course unit | Other teacher |
|---|---|---|---|
| Read the competency catalogue | Yes | Yes | Yes |
| Create, edit or delete a competency of the catalogue | Yes | No (403) | No (403) |
| Change the competency weights of the course unit | Yes | Yes | No (403) |
| Add or remove a course unit in a student's history (form or CSV) | Yes | No (403) | No (403) |
| Choose ENROLLED / PASSED / FAILED | No: always calculated | No | No |
| Set, change or delete a final grade | Yes | Yes | No (403) |
| Create or change a project of the course unit (only with students enrolled in it that year) | Yes | Yes | Yes, if they teach it |
| Delete a project | Yes (any) | Own projects | Own projects |
| Edit or delete degrees, course units and accounts | Yes | No (403) | No (403) |
| See and manage the calendar of the course unit | Yes | Yes | Yes, if they teach it |

A project belongs to a course unit and an academic year, both required. A teacher can only create
or change projects for the course units they teach (an admin, for any), and only students enrolled
in that course unit in that year (with a record of it in that year, graded or not) can take part:
the project form only shows those, and the backend refuses the others with the reason. Projects made
before this rule keep their students until they are edited.

The login token is valid for hours, so the role is no longer read from it: `AccountTokenConverter`
reads the account from the database on every request. A deleted account loses access at once
(401) and a changed role applies at once.

## 2. Competencies: catalogue and course-unit weights

The specification separates the **global catalogue** of competencies from the competencies
**of a course unit**. In our model the catalogue is the `Competency` table and the competencies
of a course unit are its weights (`CourseUnitCompetency`). So:

- only admins change the catalogue (including codes, which can now be edited); teachers see it
  read-only;
- the weights of a course unit are changed by an admin or by its teacher in charge.

**Ambiguity reported:** the specification also mentions competencies "assessed in the context of
a course unit". The model has no such thing: a teacher's initial assessment (UC13) belongs to a
student, not to a course unit. Initial assessments therefore keep their existing rule (any
teacher), and no global editing was given to teachers.

## 3. Academic records: calculated status and semester

- **Status.** ENROLLED, PASSED and FAILED are calculated from the final grade by
  `RecordStatus.forGrade`: no grade ⇒ ENROLLED, 10 or more ⇒ PASSED, below 10 ⇒ FAILED. This reuses
  the existing scale (0–20) and passing grade (10, `AcademicRecord.PASSING_GRADE`). The model only
  stores final grades; there are no provisional grades, so every stored grade counts.
- **Recalculation.** Setting or changing a grade recalculates the status; deleting the grade makes
  the student ENROLLED again (the enrolment stays). Removing the course unit from the history is a
  separate admin action.
- **Semester.** It comes from the course unit when the student is enrolled. A record keeps it
  afterwards, so moving a course unit to another semester does not rewrite older records.
- **Clients cannot choose them.** The API and the CSV import still accept `semester` and `status`
  (older clients and files send them), but only with the calculated values; anything else is
  refused with 400. The form no longer shows them.
- **Duplicates.** One record per student, course unit and academic year; a repeated attempt is in
  another year.

**The Delete button that did nothing.** It used `window.confirm`. Browsers can block these dialogs
without showing anything (for example after "prevent this page from creating additional dialogs",
or in embedded browsers): `confirm` then answers "no" at once and the handler stopped silently,
with no request and no message. All confirmations now use an in-page dialog (`ConfirmDialog`,
`useConfirm`). The button now deletes the **grade** (the status goes back to ENROLLED), as the
specification asks; removing the whole enrolment is the admin's "Remove".

**Existing data.** The old rules already forced the status to match the grade, so no migration
is needed. This query lists any record that would not match (it should return nothing):

```sql
SELECT id, status, grade FROM academic_record
WHERE (grade IS NULL AND status <> 'ENROLLED')
   OR (grade >= 10 AND status <> 'PASSED')
   OR (grade < 10 AND status <> 'FAILED');
```

## 4. Unique codes and names

For degrees, course units and competencies, the code is unique and the name is unique, each on
its own. Codes are stored in capitals and names without extra spaces (`Names`); names are
compared ignoring case. The check runs on create and on edit (excluding the record itself), with
a specific message ("Degree code LEI already exists", "A course unit named … already exists").

The database also has a unique constraint on each code and each name. On MySQL the default
collation ignores case (and accents), so two requests at the same moment cannot both save the
same name; the second one fails in the database and is answered with 409 instead of 500.

**Before deploying on an existing database**, look for names that are already repeated (nothing
is merged or deleted automatically; if Hibernate cannot add a constraint it only logs a warning):

```sql
SELECT LOWER(TRIM(name)) AS name, COUNT(*) FROM degree GROUP BY LOWER(TRIM(name)) HAVING COUNT(*) > 1;
SELECT LOWER(TRIM(name)) AS name, COUNT(*) FROM course_unit GROUP BY LOWER(TRIM(name)) HAVING COUNT(*) > 1;
SELECT LOWER(TRIM(name)) AS name, COUNT(*) FROM competency GROUP BY LOWER(TRIM(name)) HAVING COUNT(*) > 1;
```

## 5. Deleting safely

Nothing related (grades, enrolments, weights, assessments…) is deleted silently. Each feature that
refers to degrees, course units, competencies or accounts provides a `UsageCheck`, and deletions
ask all of them through `UsageChecks`. If anything still uses the data, the deletion is refused
with 409 and the message lists what uses it, e.g. "Course unit BD cannot be deleted because it is
still used by: 2 academic records, 2 competency weights". New features add their own check
without changing the existing deletions (the calendar did exactly that).

| Deleting | Refused while |
|---|---|
| Degree | students or course units belong to it; calendar assessments are for it |
| Course unit | academic records, competency weights, projects or calendar assessments use it |
| Removing a degree from a course unit | students of that degree have records in it; assessments of that degree exist |
| Competency | course-unit weights, initial assessments or projects use it |
| Account | it is your own, it is the last admin, or it owns projects or saved groups, or teaches course units |
| Project | its groups were generated (saved groups must stay consultable, brief section 3.1) |

An assessment keeps existing when the account that scheduled it is deleted; it just has no author
(`ON DELETE SET NULL`).

## 6. Course-unit filters

The course-unit table can be filtered by code and name (part of the text, ignoring case and
accents), degree, ECTS, curricular year and semester. The filters are applied by the backend
(`GET /api/course-units?…`) and combined: a course unit must match all of them; empty filters are
ignored. There is no pagination, and the list keeps its curricular order.

## 7. Assessment calendar

- **Model.** `AssessmentEvent`: course unit, degree, title, date, optional start and end time,
  description, author, creation and change times. It is not called `Assessment` because that word
  already means a teacher's initial assessment of a student (`CompetencyAssessment`).
- **Degree.** The degree (*curso*) comes from the course unit; when the course unit belongs to
  several degrees, the teacher chooses one of them.
- **Overlaps.** Two assessments of the same degree on the same day clash when start A < end B and
  start B < end A. One that starts when the other ends is fine. An assessment without times takes
  the whole day (a proposal of the specification, kept as is). When a change is made, the
  assessment itself is ignored. If the clash is with an assessment the teacher cannot see, the
  message only says that the time is not available.
- **Simultaneous requests.** Every change first locks the degree's row (`PESSIMISTIC_WRITE`) and
  runs with READ COMMITTED isolation, so changes to the same degree's calendar happen one after
  the other and the second one sees what the first saved. `AssessmentEventConcurrencyTest` sends
  several overlapping requests at once: exactly one is saved.
- **Time zone.** Dates and times are stored as local values of Europe/Lisbon (`TimeConfig`), so a
  date never moves because of UTC conversions.
- **Upcoming and history.** An assessment is upcoming until it ends (its end time, or the end of
  its day) and then appears in the history. Nothing is changed in the database: the backend works
  it out from the current time, and the pages reload when they become visible again and when the
  next assessment ends. A past assessment moved to the future is upcoming again.
- **Who sees what.** A teacher sees and manages the assessments of the course units they teach
  (in charge or not); an admin sees all of them.
- **Interface.** Month (default), week, day and agenda views; previous / Today / next, a date
  picker and the title of the period; clicking an empty day or a free time creates an assessment
  there; assessments can be dragged to another day or time and their duration changed in the week
  and day views; a refused move goes back to where it was, with the reason. The form is always an
  alternative to dragging, works with the keyboard and shows errors next to the fields. Colours
  per course unit always come with the course unit's code and a legend. On small screens the
  agenda is shown first. The home page shows the next five assessments, from the same API.
- **No calendar library.** FullCalendar (MIT) was considered, but it would add several
  dependencies to download and its React 19 support had to be checked; the views needed are
  simple enough to build with the existing React code and styles, without changing the stack.

## 8. Other decisions

- Screens stay in English, like the rest of the application, so the specification's labels were
  translated ("Assessment calendar", "New assessment", "See all", "+3 more").
- The demo data assigns teachers to the demo course units (`CourseUnitStaffDemoData`): "teacher" is
  in charge of AED, BD and QS and also teaches IP; "teacher2" is in charge of IP, POO, MD, ES and RC
  and also teaches AED. Without it no teacher could change grades in a fresh demo. No demo
  assessments are created: the calendar starts empty.
- CSV imports add course units to histories, so they became admin only (the Import page too).

## 9. Tests

The automated tests went from 219 to 339 (`./mvnw clean verify`, all passing, line coverage 98%).
The new test classes, by area:

| Area | Test classes |
|---|---|
| Teachers of course units, permissions, tokens | `CourseUnitStaffApiIntegrationTest`, `CourseUnitStaffTest`, `CourseUnitAccessTest`, `AccountTokenApiIntegrationTest`, `UsageChecksTest` |
| Grades and records | `GradePermissionApiIntegrationTest`, `AcademicRecordApiIntegrationTest`, `AcademicRecordTest`, `ImportApiIntegrationTest` |
| Degrees and course units | `StructureEditingApiIntegrationTest`, `CourseUnitFilterApiIntegrationTest`, `NamesTest` |
| Competencies | `CompetencyCatalogueApiIntegrationTest`, `CompetencyEditingApiIntegrationTest`, `CompetencyTest` |
| Projects and accounts | `GroupingContextApiIntegrationTest`, `ProjectDeletionApiIntegrationTest`, `AccountManagementApiIntegrationTest` |
| Calendar | `AssessmentEventTest`, `AssessmentEventApiIntegrationTest` (fixed clock), `AssessmentEventConcurrencyTest` |

The Postman collection has a folder "7. Corrections and calendar" with the same rules through the
running application (see [postman.md](quality/postman.md)).
