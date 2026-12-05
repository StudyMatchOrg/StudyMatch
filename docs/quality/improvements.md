# Improvements and refactoring

This covers brief section 11. We made two improvements, each driven by a measurement:
- **#88, maintainability and design:** fixing what SonarQube Cloud found;
- **#89, performance:** writing the generated groups to the database in batches, after the JMeter
  results.

Each one follows Problem → Evidence → Modification → Verification.

---

## Improvement 1 – Fixing the SonarQube findings (#88, maintainability)

### Problem

SonarQube Cloud reported 18 open issues on `main`, and the quality gate was failing. None of them
gave a wrong result we could find, but they made the code harder to read and use:
- **Five pairs of names that differ only in capitals,** such as the constant `ALL` and the field
  `all` in `TeachingScope`, or `CODE` and `code()` in both grouping strategies. They are easy to
  mix up when reading.
- **Promises that weren't awaited** in `StructurePage.jsx` and `CalendarPage.jsx`. It looked as
  if errors could be lost.
- **Calendar cells you could click but not reach with the keyboard,** and an `autoFocus`.
- **A regular expression whose precedence wasn't obvious**, and a record with an array field whose
  `equals` would compare the array by reference.

### Evidence

SonarQube Cloud analysis of `c46e18c` (5 December 2026), before the change:

| | Value |
|---|---|
| Code smells | 9 (5 blocker `java:S1845`, 4 low accessibility) |
| Bugs | 9 (7 `javascript:S9383`, 1 `java:S5850`, 1 `java:S6218`) |
| Technical debt | 70 minutes |
| Ratings (maintainability / reliability / security) | A / C / A |
| Quality gate | **Failed**: reliability rating on new code |

### Modification

PR #139, 13 files, 43 lines added and 20 removed.

**Backend:**
- Renamed the constants that clashed with a field or method: `EVERY_COURSE_UNIT`, `CODE_FORMAT`,
  `USERNAME_FORMAT`, `STRATEGY_CODE`.
- Gave the `Swap` record `equals`, `hashCode` and `toString` that compare the array's contents.
- Grouped the regular expression explicitly: `(?:^-)|(?:-$)`.

**Frontend:**
- Marked the fire-and-forget calls with `void`. Their helpers already handle errors, so this
  makes the intention visible rather than changing behaviour.
- Made the month cells focusable, and marked the week view's click areas as presentation only:
  its "+" button gives keyboard access.
- Removed the `autoFocus`.

### Verification

SonarQube Cloud analysis of `a805184`, after the change:

| | Before | After |
|---|---|---|
| Code smells | 9 | **0** |
| Bugs | 9 | **0** |
| Technical debt | 70 min | **0** |
| Ratings | A / C / A | **A / A / A** |
| Quality gate | Failed | **Passed** |

- All 339 JUnit tests pass, the frontend lint shows no warnings, and the Postman collection
  passes 106/106.
- One side effect: line coverage went from 98.0% to 97.8%, because no test calls the new `Swap`
  methods (the algorithm never compares two swaps). This is explained in
  [metrics.md](metrics.md#91-test-coverage-jacoco).

---

## Improvement 2 – Writing generated groups in batches (#89, performance)

### Problem

Generating groups is the slowest request in StudyMatch, and the one that degraded under load in
the JMeter tests ([performance.md](performance.md)):
- the average went from 138 ms with 1 user to 265 ms with 25 users;
- the p95 went from 258 ms to 532 ms.

Reading the groups barely changed. The report left open which step was responsible: calculating
the profiles, running the algorithm, or saving the result.

### Evidence

We measured the three steps on the demo project (23 students, groups of 5):

| Measurement | Result |
|---|---|
| SQL statements for one generation (MySQL general query log) | **66**, of which **49 are single-row INSERTs**: 23 `group_member`, 20 `student_group_strength`, 5 `student_group`, 1 `group_set` |
| Loading the profiles | 7 `SELECT`s, one per table, already in bulk (`ProfileService.profilesOf`) |
| Algorithm cost: balanced strategy vs random strategy, same request otherwise | about 4 ms out of 25 ms |
| Reading the same groups back | about 8 ms |

So the algorithm and the profile queries weren't the problem. Most of the extra time was **saving
the result one row at a time**, a round trip to MySQL per row, while holding a database
connection that other users were waiting for.

### Modification

Three lines in `backend/src/main/resources/application.properties`, with no code or schema
change:

```properties
spring.jpa.properties.hibernate.jdbc.batch_size=50
spring.jpa.properties.hibernate.order_inserts=true
spring.datasource.hikari.data-source-properties.rewriteBatchedStatements=true
```

- Hibernate now groups the INSERTs of the same table into a batch.
- The MySQL driver turns each batch into a single multi-row INSERT.
- The setting is a connection property, not part of the URL, so it still applies when someone
  sets their own `DB_URL`.
- The tests use the same batching (`src/test/resources/application.properties`), so they run the
  code the same way.

We considered going further. The 23 member rows still go one by one, because `GroupMember` gets
its id from MySQL's `AUTO_INCREMENT` (`IDENTITY`), and Hibernate can't batch those. Switching to
generated ids would change the schema of databases that already exist. That should come with
versioned migrations (Flyway), which we don't have yet, so we left it for later and kept this
change risk-free.

### Verification

**Statements:** one generation now sends **48** statements instead of 66. The 20 strength rows go
in a single INSERT. Checked in the MySQL general query log, running the built jar with no extra
settings.

**JMeter:**
- Same test plan (`quality/jmeter/studymatch-group-generation.jmx`) and the same computer for
  before and after: AMD Ryzen 7 7800X3D, 32 GB, Windows 11. Each run started from a fresh demo
  database and a 20-iteration warm-up.
- We ran each side twice; the table shows the average of the two runs.
- This computer is much faster than the one in performance.md, so compare the numbers within this
  table, not with that report.
- "Long load" is an extra, longer run (25 users, 40 iterations each). The report noted the
  original load run was too short to really load the server.

**Generate groups (ms):**

| Scenario | Metric | Before | After | Change |
|---|---|---|---|---|
| Baseline (1 user, 30 iterations) | Average | 27.4 | 26.0 | −5% |
| | p95 | 30.5 | 29.5 | −3% |
| Load (25 users, 10 s ramp-up, 10 iterations) | Average | 21.8 | 19.0 | −13% |
| | Median | 19.5 | 18.0 | −8% |
| | p95 | 35.5 | 25.5 | **−28%** |
| Long load (25 users, 40 iterations) | Average | 20.8 | 18.5 | −11% |
| | Median | 20.5 | 18.0 | −12% |
| | p95 | 25.5 | 23.5 | −8% |

- **Error rate:** 0% in every run.
- **Reading groups:** unchanged, at about 5 ms under load.
- **Throughput:** unchanged, at about 180 requests/s in the long run, because there JMeter is
  the limit, not the server. It runs on the same computer and sends the next request as soon as
  the previous one returns.

**Tests:** all 339 JUnit tests pass with batching on, and the Postman collection passes 106/106
against the new build.

The raw JMeter results (one before run and one after run) are in
`quality/jmeter/results/improvement-89/`.

**What this means:** on a single request the gain is small, because a local MySQL answers each
statement quickly. It grows under load: generations finish sooner and give their database
connection back sooner, which is why the p95 (the slow requests) improved the most. On a real
server, where the database is on another machine and every round trip costs more, sending 18
fewer statements per generation would matter more than it does here.

---

## For the demo: Before → Problem → Improvement → After

| | Improvement 1 (maintainability) | Improvement 2 (performance) |
|---|---|---|
| **Before** | 18 SonarQube issues, quality gate failing, reliability C | 66 SQL statements per generation; p95 under load 35.5 ms |
| **Problem** | Confusing names, unclear error handling, calendar not usable with the keyboard | Results saved one row at a time; slow requests hold a database connection |
| **Improvement** | #88: renames, explicit `void`, keyboard access, explicit regex, correct `equals` | #89: JDBC insert batching, 3 configuration lines |
| **After** | 0 issues, quality gate passing, A/A/A | 48 statements; p95 under load 25.5 ms (−28%); 0 errors |
