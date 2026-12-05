# Integration tests with Postman

Brief section 7. The collection tests the running application through its REST API:
HTTP request → controller → service → repository → MySQL → HTTP response.

- Collection: [`quality/postman/StudyMatch.postman_collection.json`](../../quality/postman/StudyMatch.postman_collection.json)
- Environment: [`quality/postman/StudyMatch-local.postman_environment.json`](../../quality/postman/StudyMatch-local.postman_environment.json)

## How to run it

1. Start MySQL and the backend with demo data (see the README). The tests use the demo accounts
   and the demo project "AED 2026/27 – Project groups".
2. In Postman: **Import** both files, choose the environment **StudyMatch local**, open the
   collection and click **Run**. Keep the order of the requests: later requests use variables
   saved by earlier ones (the login tokens, the new student's id, the project id...).
3. Export the run results (**Export results**) to `quality/postman/results/` and take a screenshot
   of the summary for the presentation.

The collection can be run again at any time: every run creates a new student and project with a
unique number.

## What is tested

| Brief test | Folder | Requests | What is checked automatically |
|---|---|---|---|
| Setup | 0. Setup | 6 | Login of the three demo accounts (tokens saved as variables); identifiers of IP, AED, LEI and Programming. |
| 1 – Successful operation | 1. Successful operation | 2 | Search Ana Sousa by number; her profile: status 200, scores between 0 and 1, every known score has evidence. |
| 2 – Invalid operation | 2. Invalid operations | 4 | Grade 25 (400, message; sent by the admin, who adds course units to histories), student without a name (400, field named), unknown student (404), malformed JSON (400). |
| 3 – Persistence | 3. Persistence | 2 | Create a student, read it back: every field is the same as submitted. |
| 4 – Complete workflow | 4. Complete workflow | 8 | The admin adds a grade to the new student (status and semester calculated) → profile shows it (0.90, ACADEMIC) → the admin enrols the student in AED → find enrolled students → create a project with them (planned 2 + 2) → generate groups (every student once) → read the saved groups → they are in the project's history. Identifiers pass between requests in variables. |
| 5 – Group generation | 5. Group generation | 4 | Generate the AED groups: groups of 4 or 5, every student exactly once, not worse than random groups; consult them again; export them as CSV (one line per student). |
| Security (section 12.2) | 6. Security checks | 6 | No token (401), invalid token (401), teacher on an admin endpoint (403), another teacher's project (404), a `<script>` student name is stored and returned as plain text. |
| Corrections and calendar | 7. Corrections and calendar | 14 | The status (FAILED for 8) and semester are calculated; a teacher cannot add course units (403); a teacher who is not in charge of AED cannot change its grade (403) while the teacher in charge can (PASSED), and deleting the grade makes the student ENROLLED again; teachers cannot change the competency catalogue (403); a teacher cannot make a project for a course unit she does not teach (403), and a student not enrolled in the course unit cannot take part (400); course-unit filters combined (LEI, 6 ECTS, year 2, semester 1 → only BD); a repeated course-unit name is refused (409); an assessment is scheduled, an overlapping one of the same degree is refused (409) and it is deleted again. |

**Total:** 46 requests and 106 automated assertions.

Folder 7 leaves the data as it was (the grade it sets is deleted again and so is the assessment), so
the collection can still be run several times on the same database.

## Results

| Date | Requests | Assertions passed | Assertions failed | Run time |
|---|---|---|---|---|
| 05/12/2026, 1st run (fresh demo database) | 46 | 106 | 0 | 1.2 s |
| 05/12/2026, 2nd run (same database) | 46 | 106 | 0 | 1.2 s |

The runs used `main` with the demo data on MySQL 8.4. The run time doesn't include Postman's own
pauses between requests; in Postman's Collection Runner the same run takes a few seconds more.

**Interpretation:** every assertion passes, so the layers work together on a real MySQL database:
- data is saved and read back;
- invalid input is refused with the right status (400, 404, 409);
- the permission rules hold: 401 without a login, 403 for the wrong role or a course unit the
  teacher isn't in charge of, and 404 for another teacher's project;
- the calculated fields come out right (record status, semester, profile values, group sizes).

The second run passing on the same database shows the collection cleans up after itself (folders
6 and 7), so it can be used as a quick regression check before every merge.
