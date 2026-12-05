# Software quality metrics

These numbers are from `main` on 5 December 2026, at commit `c46e18c`, which includes all the
corrections and the assessment calendar. We took JaCoCo from a local `./mvnw clean verify` and
SonarQube Cloud from the analysis GitHub Actions ran on the same commit.

## Where they come from

- **JaCoCo** runs with every build. After `./mvnw clean verify` in `backend`, open
  `backend/target/site/jacoco/index.html`. The build fails if line coverage drops below 80%.
- **SonarQube Cloud** runs in GitHub Actions ([`build.yml`](../../.github/workflows/build.yml)) on
  every push to `main` and on every pull request. The workflow builds the backend and runs the
  tests, then sends the code and the JaCoCo report to SonarQube Cloud. The results are at
  <https://sonarcloud.io/project/overview?id=StudyMatchOrg_StudyMatch>.

Coverage only counts the backend. The frontend has no unit tests (we test it through the API with
Postman and by hand in the browser), and the demo data loaders only exist for the demo. SonarQube
still analyses the frontend for bugs, code smells and duplication.

## 9.1 Test coverage (JaCoCo)

| Package | Line coverage | Branch coverage |
|---|---|---|
| **Whole backend** | **98.0%** (1981 of 2021 lines) | **88.8%** |
| `domain` (profile, cold start, group formation, calendar rules) | 96.8% | 87.5% |
| `service` | 98.8% | 91.1% |
| `controller` | 99.2% | 75.0% |
| `security` | 98.1% | 86.7% |
| `dto` | 100% | 80.0% |

SonarQube Cloud shows the same numbers (98.0% lines, 88.8% branches, 95.6% combined).

**What isn't covered:** only 40 lines in the whole backend aren't covered, and none of them hold
business logic. They are:
- the `main` method of `StudyMatchApplication`;
- the "service is down" branch of `HealthService`;
- a few defensive checks in the entities (`GroupingContext`, `UserAccount`, `CourseUnit`,
  `Evidence`) that the services already enforce before reaching them.

The controller branch coverage looks low (75%), but the package only has 4 branches in total, so
one untested branch is a quarter of them.

We decided not to write tests just to raise these numbers. The important parts (profile
calculation, cold start, group formation, permissions and the calendar overlap rule) are already
above 95%.

## 9.2 Cyclomatic complexity (SonarQube)

| | Backend | Frontend |
|---|---|---|
| Lines of code | 5761 | 5521 |
| Cyclomatic complexity | 1007 | 1001 |
| Cognitive complexity | 392 | 309 |

The most complex files:

| File | Cyclomatic | Cognitive |
|---|---|---|
| `frontend/src/pages/CalendarPage.jsx` | 108 | 37 |
| `backend/.../service/AssessmentEventService.java` | 51 | 25 |
| `backend/.../service/StudentSearchService.java` | 44 | 24 |
| `backend/.../domain/BalancedGroupingStrategy.java` | 19 | 27 |
| `backend/.../service/AcademicRecordCsvParser.java` | 27 | 27 |

**Why these are complex, and whether that's acceptable:**

- **`AssessmentEventService`** has a lot of small decisions to make:
  - who may see or change an event (admin, teacher in charge, other teachers);
  - the calendar filters;
  - date and time validation;
  - the overlap rule between assessments of the same degree.

  Each method on its own is short. The complexity is spread out, not stuck in one place, so we
  think it's acceptable.
- **`BalancedGroupingStrategy`** gets its cognitive complexity from the swap search, which is
  nested loops over pairs of groups and pairs of members. That's what the algorithm is, and the
  tests cover it well, so we're keeping it as it is.
- **`CalendarPage.jsx`** is the one we would change. It loads the data, holds the view state,
  handles drag-and-drop and resizing, and opens the form, all in one component. Moving the
  drag-and-drop logic into its own hook would make it easier to read and change. This is a good
  candidate for the maintainability improvement (#88).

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

| | Value |
|---|---|
| Maintainability issues (code smells) | 9 |
| By severity | 5 blocker, 4 low |
| Technical debt | 70 minutes |
| Maintainability rating | A |

The findings, grouped:

| Finding | Why it matters | Decision | Action |
|---|---|---|---|
| **5 × field names that differ only in case** (`java:S1845`): `ALL` vs `all` in `TeachingScope`, `CODE` vs `code` in `Competency`, `UserAccount` and both grouping strategies | Two names that only differ in capitals are easy to mix up when reading. SonarQube rates it "blocker", but nothing is wrong at runtime. | Fix: renaming takes a few minutes and makes the code clearer | #88 |
| **4 × frontend accessibility** (`javascript:S6848`, `S6852`, `S9379`): the calendar grid cells are clickable `div`s and can't be reached with the keyboard; one form uses `autoFocus` | Keyboard users can't create an assessment by clicking a day | Fix the calendar cells (add `tabIndex` and a key handler). Keep the `autoFocus`, which is on purpose: it puts the cursor in the grade field when the dialog opens. | #88 |

**Reliability:** SonarQube also reports 9 bugs (reliability rating C), and these are why the
quality gate currently fails ("reliability rating on new code"):
- 7 are promises in `StructurePage.jsx` and `CalendarPage.jsx` that aren't awaited, even though
  the errors are handled inside the helper they call;
- 1 is a regular expression in `GroupSetExportService` that would read better with explicit
  grouping;
- 1 is a record with an array field in `BalancedGroupingStrategy` (`equals` doesn't compare the
  array's contents, but we never compare those records).

None of them causes a wrong result we could find. They are all quick to fix, and fixing them makes
the quality gate pass, so they belong in #88 too.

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
tested through the real API.

How we counted:
- "Sprint 2" is the code at the end of Sprint 2 (`76240b9`) and "Sprint 3" is `c46e18c`.
- We counted `Tests run` per test class in the surefire reports.
- A class counts as an integration test if it starts Spring (`@SpringBootTest`, `@DataJpaTest`).
- The Postman number is the collection in `quality/postman/` (#114).

## 10. Quality summary

| Metric | Result | Interpretation |
|---|---|---|
| Line coverage | 98.0% | Well above our 80% build check; the uncovered lines aren't business logic |
| Branch coverage | 88.8% | Good; the gaps are defensive checks in entities |
| Cyclomatic complexity | 1007 backend, 1001 frontend | Reasonable for the size of the project; `CalendarPage.jsx` is the one component worth splitting |
| Duplicated lines | 0.0% | Shared rules live in one place (`CourseUnitAccess`, `UsageChecks`) |
| Maintainability issues | 9 (rating A, 70 min of debt) | Mostly naming and accessibility, all quick to fix in #88 |
| Team-selected metric (automated tests) | 97 → 445 | Tests grew with the features, and none was removed |
