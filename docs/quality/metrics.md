# Software quality metrics

These numbers are from `main` on 5 December 2026, at commit `a805184`, which includes the
corrections, the calendar and the SonarQube fixes of #88. We took JaCoCo from a local
`./mvnw clean verify` and SonarQube Cloud from the analysis GitHub Actions ran on the same commit.
The screenshots below are from `c972fe4`, which only added this document, so the numbers are the
same.

## Where they come from

- **JaCoCo** runs with every build. After `./mvnw clean verify` in `backend`, open
  `backend/target/site/jacoco/index.html`. The build fails if line coverage drops below 80%.
- **SonarQube Cloud** runs in GitHub Actions ([`build.yml`](../../.github/workflows/build.yml)) on
  every push to `main` and on every pull request. The workflow builds the backend and runs the
  tests, then sends the code and the JaCoCo report to SonarQube Cloud. The results are at
  <https://sonarcloud.io/project/overview?id=StudyMatchOrg_StudyMatch>.

**Why SonarQube Cloud and not SonarQube Community Build.** The brief names Community Build, the
edition you install on your own server. We used SonarQube Cloud, the hosted edition of the same
product:
- It uses the same code analyzers, so the metrics the brief asks for are calculated the same way:
  complexity, duplicated lines, maintainability issues and the imported JaCoCo coverage.
- We kept the built-in defaults: the "Sonar way core" quality profile and the "Sonar way" quality
  gate.
- The main reason is that it runs by itself on every pull request, with nothing to install or
  keep running. Every change was analysed before it was merged, and the reviewer saw the result in
  the PR. A Community Build server would have had to run on one person's laptop.

Coverage only counts the backend. The frontend has no unit tests (we test it through the API with
Postman and by hand in the browser), and the demo data loaders only exist for the demo. SonarQube
still analyses the frontend for bugs, code smells and duplication.

## 9.1 Test coverage (JaCoCo)

| Package | Line coverage | Branch coverage |
|---|---|---|
| **Whole backend** | **97.8%** (1981 of 2026 lines) | **87.4%** (651 of 745) |
| `domain` (profile, cold start, group formation, calendar rules) | 96.2% | 84.6% |
| `service` | 98.8% | 91.1% |
| `controller` | 99.2% | 75.0% |
| `security` | 98.1% | 86.7% |
| `dto` | 100% | 80.0% |

SonarQube Cloud shows the same numbers (97.8% lines, 87.4% branches, 95.0% combined).

![JaCoCo report: coverage per package](screenshots/jacoco-report.png)

*The JaCoCo report (`backend/target/site/jacoco/index.html`).*
- The first "Cov." column is **instruction** coverage (96%), and the second is **branch** coverage
  (87%).
- Line coverage comes from the "Lines" columns: 45 of 2,026 lines missed, so 97.8%.
- The same numbers, class by class, are in [`quality/jacoco/jacoco.csv`](../../quality/jacoco/jacoco.csv),
  the report's CSV export.

**What isn't covered:** only 45 lines in the whole backend aren't covered, and none of them hold
business logic.

- **The biggest gap is new.** In #88 we gave the small `Swap` record inside
  `BalancedGroupingStrategy` its own `equals`, `hashCode` and `toString`, because SonarQube pointed
  out that a record with an array field compares the array by reference. The algorithm never
  compares two swaps, so no test calls these methods. That's 5 lines and 12 branches, and it's why
  coverage went from 98.0% to 97.8% (lines) and from 88.8% to 87.4% (branches) after #88.
- **The rest:**
  - the `main` method of `StudyMatchApplication`;
  - the "service is down" branch of `HealthService`;
  - a few defensive checks in the entities (`GroupingContext`, `UserAccount`, `CourseUnit`,
    `Evidence`) that the services already enforce before reaching them.

The controller branch coverage looks low (75%), but the package only has 4 branches, so one
untested branch is a quarter of them.

We decided not to write tests just to raise these numbers. The important parts (profile
calculation, cold start, group formation, permissions and the calendar overlap rule) are already
above 95%. If we wanted the `Swap` methods covered, a three-line test would do it, but it would be
testing Java's record rules rather than our logic.

## 9.2 Cyclomatic complexity (SonarQube)

| | Backend | Frontend |
|---|---|---|
| Lines of code | 5779 | 5523 |
| Cyclomatic complexity | 1015 | 1001 |
| Cognitive complexity | 393 | 309 |

The most complex files:

| File | Cyclomatic | Cognitive |
|---|---|---|
| `frontend/src/pages/CalendarPage.jsx` | 108 | 37 |
| `frontend/src/components/calendar/AssessmentForm.jsx` | 58 | 31 |
| `backend/.../domain/BalancedGroupingStrategy.java` | 27 | 28 |
| `backend/.../service/AcademicRecordCsvParser.java` | 27 | 27 |
| `backend/.../service/AssessmentEventService.java` | 51 | 25 |

**Why these are complex, and whether that's acceptable:**

- **`AssessmentEventService`** has the highest cyclomatic complexity in the backend. It has many
  small decisions to make:
  - who may see or change an event (admin, teacher in charge, other teachers);
  - the calendar filters;
  - date and time validation;
  - the overlap rule between assessments of the same degree.

  Each method on its own is short. The complexity is spread out, not stuck in one place, so we
  think it's acceptable.
- **`BalancedGroupingStrategy`** gets its cognitive complexity from the swap search, which is
  nested loops over pairs of groups and pairs of members. That's what the algorithm is, and the
  tests cover it well, so we're keeping it as it is. Its cyclomatic complexity went up from 19 to 27
  in #88 because of the new `Swap` methods, not because the algorithm changed.
- **`AcademicRecordCsvParser`** checks every column of every line of an imported file and reports
  problems line by line, so the good lines are still imported and the teacher sees exactly which
  ones to fix. The branches are the validation rules
  themselves, so we're keeping it.
- **`CalendarPage.jsx`** is the one we would change. It loads the data, holds the view state,
  handles drag-and-drop and resizing, and opens the form, all in one component. Moving the
  drag-and-drop logic into its own hook would make it easier to read and change. We didn't do it
  this sprint, because the calendar arrived late and it works; it is the first thing to refactor
  next.

## 9.3 Duplicated lines (SonarQube)

| | Value |
|---|---|
| Duplicated lines | 0.0% |
| Duplicated blocks | 0 |

SonarQube found no duplicated blocks. There are short repeated patterns: every service that
changes course-unit data asks `CourseUnitAccess` for permission, and every "can't delete" answer
goes through `UsageChecks`. These are calls to shared code, not copies of it, so there's nothing to
refactor here.

## 9.4 Maintainability issues (SonarQube)

| | Before #88 (`c46e18c`) | Now (`a805184`) |
|---|---|---|
| Maintainability issues (code smells) | 9 (5 blocker, 4 low) | **0** |
| Reliability issues (bugs) | 9 | **0** |
| Technical debt | 70 minutes | **0** |
| Maintainability / reliability / security rating | A / C / A | **A / A / A** |
| Quality gate | Failed (reliability on new code) | **Passed** |

![SonarQube Cloud overview of main: quality gate passed, 0 issues, A ratings, 95.0% coverage, 0.0% duplication](screenshots/sonarcloud-overview.png)

*SonarQube Cloud, overall code of `main`.*

The findings we had, and what #88 did about them:

| Finding | Why it matters | Decision | Action in #88 |
|---|---|---|---|
| **5 × names that differ only in case** (`java:S1845`): `ALL` vs `all` in `TeachingScope`, `CODE` vs `code` in `Competency`, `UserAccount` and both grouping strategies | Two names that only differ in capitals are easy to mix up when reading | Fix | Renamed to `EVERY_COURSE_UNIT`, `CODE_FORMAT`, `USERNAME_FORMAT` and `STRATEGY_CODE` |
| **4 × frontend accessibility** (`javascript:S6848`, `S6852`, `S9379`): clickable calendar cells that the keyboard couldn't reach, and an `autoFocus` | Keyboard users couldn't use the calendar the same way | Fix | Month cells are focusable; the week view's click areas are marked as presentation, and its "+" button gives keyboard access; `autoFocus` removed |
| **7 × promises not handled** (`javascript:S9383`) in `StructurePage.jsx` and `CalendarPage.jsx` | It looked as if errors could be lost, but the helpers already handle them | Fix the signal, not the behaviour | Marked the calls with `void` to show they are fire-and-forget on purpose |
| **Regex precedence** (`java:S5850`) in `GroupSetExportService` | `^-\|-$` reads ambiguously | Fix | Grouped as `(?:^-)\|(?:-$)` |
| **Record with an array** (`java:S6218`) in `BalancedGroupingStrategy` | `equals` would compare the array by reference | Fix, even though we never compare swaps | Wrote `equals`, `hashCode` and `toString` that compare the contents (see 9.1) |

There are no vulnerabilities and no security hotspots.

## 9.5 Team-selected metric: number of automated tests

**Why this metric:** the brief asks for regression testing. Counting the automated tests by type,
sprint by sprint, shows whether new features come with tests and that the old tests were kept. No
test was deleted; see section 9 of the Sprint 3 design.

| Type | Sprint 2 | Sprint 3 |
|---|---|---|
| JUnit unit tests (domain and services, no Spring context) | 62 | 181 |
| JUnit integration tests (Spring Boot with H2) | 35 | 158 |
| Postman assertions | 0 | 106 |
| **Total** | **97** | **445** |

The JUnit tests went from 97 to 339, and every one passes. Integration tests grew the most, because
most of Sprint 3 is permission rules: who can see, change or delete what. Rules like that are best
tested through the real API. On top of these, the JMeter plan (#85) and the ZAP scan (#87) are
repeatable, but they measure performance and security rather than check behaviour, so we don't
count them here.

How we counted:
- "Sprint 2" is the code at the end of Sprint 2 (`76240b9`) and "Sprint 3" is `a805184`.
- We counted `Tests run` per test class in the surefire reports.
- A class counts as an integration test if it starts Spring (`@SpringBootTest`, `@DataJpaTest`).
- The Postman number is the collection in [`quality/postman/`](../../quality/postman/) (see
  [postman.md](postman.md)).

## 10. Quality summary

| Metric | Result | Interpretation |
|---|---|---|
| Line coverage | 97.8% | Well above our 80% build check; the uncovered lines aren't business logic |
| Branch coverage | 87.4% | Good; the gaps are defensive checks and the new `Swap` methods |
| Cyclomatic complexity | 1015 backend, 1001 frontend | Reasonable for the size of the project; `CalendarPage.jsx` is the one component worth splitting |
| Duplicated lines | 0.0% | Shared rules live in one place (`CourseUnitAccess`, `UsageChecks`) |
| Maintainability issues | 0 (was 9); 0 bugs (was 9) | All fixed in #88; ratings A/A/A and the quality gate passes |
| Team-selected metric (automated tests) | 97 → 445 | Tests grew with the features, and none was removed |
