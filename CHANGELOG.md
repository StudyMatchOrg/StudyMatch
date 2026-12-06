# Changelog

The main changes of StudyMatch, sprint by sprint. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and versions follow
[Semantic Versioning](https://semver.org/).

## [1.0.0] – 2026-12-06 – Sprint 3: group formation and final release

### Added

- **Login with roles:** administrator and teacher accounts, signed login tokens, and an Accounts
  page. Teachers only see their own projects; administrators manage accounts, the academic
  structure and students (#73, #74).
- **Projects:** teachers choose the students (or load the ones enrolled in a course unit), the
  group size and the competencies that matter, with their importance (#76).
- **Automatic group formation:** balanced groups of complementary students, making the weakest
  group as strong as possible; cold-start students are placed using the class average adjusted
  by the teacher's estimate. Group sizes differ by at most one (23 students in groups of 5:
  5 + 5 + 5 + 4 + 4), impossible splits come with a warning (#75, #79).
- **Explained and saved groups:** each group shows its members, its strength in every relevant
  competency and who carries it, its strengths and gaps, and the comparison with random groups.
  Every generation is saved and can be consulted later (#79).
- **Random strategy** as an option and as the baseline every generation is compared with (#75).
- **Student search and filters:** name ignoring accents, degree, year, course unit, minimum
  competency score, students without grades, sorting (#77).
- **Editing competencies and course-unit weights** (#78), and **creating degrees and course
  units** (#80).
- **CSV export of groups**, ready for Excel with Portuguese settings (#81).
- **Deleting students**, except those in saved groups (#82).
- **Teachers of course units:** each course unit has a teacher in charge and other teachers,
  chosen by an administrator. Grades and competency weights of a course unit are changed by its
  teacher in charge (#106).
- **Assessment calendar:** month, week, day and agenda views of the assessments of the course
  units a teacher teaches; create by clicking a day or a free time, drag to another day or time,
  change the duration; assessments of the same degree cannot overlap; upcoming assessments and
  history; the home page shows the next five (#110, #113).
- **Editing and deleting** degrees, course units (#108), competencies (#111), accounts (#112) and
  projects (#107). Nothing still in use is deleted: the reason is shown instead.
- **Course-unit filters:** code, name, degree, ECTS, curricular year and semester, combined (#108).
- Demo data: accounts, a class of 23 students enrolled in AED, a ready-made project (#76) and the
  teachers of the demo course units (#106).
- Postman collection with 106 automated assertions, JMeter test plan, SonarQube Cloud analysis
  with the test results and JaCoCo coverage on every pull request, and quality, performance and
  security reports (#84 to #89, #114).
- Sprint 3 design document, the document of the corrections and the calendar, and updated use
  cases, domain model and architecture (#72, #83, #115).

### Changed

- Every API endpoint except the health check and the login now needs a login; the Sprint 2
  integration tests run as an administrator (#73).
- The student list endpoint (`GET /api/students`) accepts search filters (#77).
- The status of an academic record (enrolled, passed, failed) is always calculated from its final
  grade, and its semester comes from the course unit; neither can be chosen. Only administrators
  add course units to a student's history, also by CSV import (#109).
- Only administrators change the catalogue of competencies; teachers see it read-only (#111).
- A project belongs to a course unit and an academic year: teachers only make projects for the
  course units they teach, and only students enrolled in it that year can take part (#116).
- Codes and names of degrees, course units and competencies are each unique (#108, #111).
- The role of an account is read from the database on every request, so a deleted account or a
  changed role applies at once (#106).
- The first page after logging in is the home page (#106, #113).

### Improved

- Maintainability: every SonarQube Cloud finding was fixed (18 issues to 0, technical debt 70 min to
  0, ratings A/A/A, quality gate passing), including keyboard access to the calendar (#88).
- Performance: generated groups are written to the database in batches, so a generation sends 48
  SQL statements instead of 66; under load the p95 of "Generate groups" went down by 28% (#89).

### Fixed

- Continuous integration runs again: the workflows were back in `.github/workflows` (#70).
- Seven tests of the evidence rule lost in Sprint 2 were restored (#71).
- The Postman collection, removed from `main` by mistake in a revert, was restored and updated
  (#114).
- Saved groups could not be read after the transaction that loaded them (found before release,
  with a regression test) (#79).
- Deleting a grade did nothing when the browser blocked its confirmation dialog: confirmations are
  now shown inside the page, and deleting a grade sets the student back to enrolled (#107, #109).

## [0.2.0] – 2026-10-20 – Sprint 2: student profile and cold start

### Added

- Students with degree and enrolment year; degrees and course units with ECTS (#46, #47).
- Academic history with several attempts per course unit and grade rules (#49).
- Competencies and the weight with which each course unit develops them (#50).
- Competency profile calculated from the best grade of each course unit, with confidence and the
  evidence behind every score (#51).
- Cold-start strategy: teacher assessments that count less as grades arrive (#52).
- CSV import of academic history, with a per-line report of rejected lines (#53).
- Navigation and the student page (#48); Sprint 2 design document (#55).

## [0.1.0] – 2026-10-15 – Sprint 1: project foundation

### Added

- Repository, board, labels, workflow and conventions with a Definition of Done.
- Technology stack, use cases, domain model and architecture.
- Full-stack skeleton: React frontend, Spring Boot backend, MySQL persistence, and an
  end-to-end health check.
- Continuous integration for the backend and the frontend.
