# Basic security assessment

This covers brief section 12: an automated scan with OWASP ZAP and a set of manual security
tests. The security design (roles, login tokens, who owns what) is in section 8 of
[sprint-3-design.md](../sprint-3-design.md).

Everything here was run on 5 December 2026 against `main` (commit `c46e18c`). The app ran locally:
the backend on port 8080 with the demo data on a fresh MySQL database, and the frontend on the Vite
development server on port 5173.

## 12.1 Automated scan with OWASP ZAP

### How we ran it

The API needs a login for almost everything. A plain "Automated Scan" in the ZAP window would only
see `401` answers, so we ran ZAP from the command line with an automation plan that does this:

1. **Logs in as the demo admin.** A replacer rule adds `Authorization: Bearer <token>` to every
   request to `http://localhost:8080/api/`. Admin is the role that can reach every endpoint.
2. **Visits every `GET` endpoint of the API** (26 URLs, with real ids and filters), plus the login
   request. The API is JSON only, so there are no links for a spider to follow.
3. **Spiders the frontend** at `http://localhost:5173`.
4. **Runs the passive scan**, then **an active scan** of the API and of the frontend with the
   default policy. Only `GET` requests and the login were attacked, so the scan never changed any
   data.
5. **Writes the reports** to [`quality/security/zap-report.html`](../../quality/security/zap-report.html)
   and `zap-report.json`.

We checked that ZAP really sent the token: through ZAP, `GET /api/accounts`, which is admin only,
answered `200` rather than `401`.

To run it again:

```
zap.bat -cmd -port 8090 -autorun quality/security/zap-plan.yaml
```

Run it from the repository root, after putting a fresh admin token (from `POST /api/auth/login`)
into [`zap-plan.yaml`](../../quality/security/zap-plan.yaml). ZAP's own port has to differ from
8080, because the backend already uses 8080.

### Results

| | Value |
|---|---|
| Date and ZAP version | 5 December 2026, OWASP ZAP 2.17.1 |
| URLs scanned | API: 26 `GET` endpoints + `POST /api/auth/login`; frontend: `http://localhost:5173` (9 URLs found) |
| Active scan requests | 3596 against the API, 241 against the frontend (51 scan rules each) |
| Alerts: high / medium / low / informational | **0 / 2 / 1 / 3** |

| Alert | Risk (confidence) | Where |
|---|---|---|
| Content Security Policy (CSP) header not set | Medium (High) | Frontend (Vite dev server) |
| Missing anti-clickjacking header | Medium (Medium) | Frontend (Vite dev server) |
| X-Content-Type-Options header missing | Low (Medium) | Frontend (Vite dev server) |
| Information disclosure – suspicious comments | Informational | Frontend, `/@vite/client` |
| Modern web application | Informational | Frontend |
| User agent fuzzer | Informational | API, `/api` and `/api/auth` |

The active scan found **nothing in the API**: no SQL injection (318 attempts plus the timing-based
variants), no command injection, path traversal, template injection or open redirect.

### Analysis of the alerts

| Alert | Risk | Component | Real problem? | Decision |
|---|---|---|---|---|
| CSP header not set | Medium | Frontend | Only partly. The Vite development server sends no security headers at all; it isn't meant to be deployed. A real deployment of the built frontend should send a CSP. | Don't change the dev server. Add the header in the web server that serves the built frontend (see below). |
| Missing anti-clickjacking header | Medium | Frontend | Same as above: missing on the dev server only. The API already sends `X-Frame-Options: DENY`. | Same as above. |
| X-Content-Type-Options missing | Low | Frontend | Same as above. The API already sends `nosniff`. | Same as above. |
| Suspicious comments | Info | `/@vite/client` | False positive: it's a comment in Vite's own client code, which only exists in development, and it matched on the word "FROM". | Ignore. |
| Modern web application | Info | Frontend | No. ZAP is only noting that the page is a single-page app. | Ignore. |
| User agent fuzzer | Info | API | No. ZAP got slightly different answers for different user agents on `/api` and `/api/auth`, which aren't real endpoints, only path prefixes. | Ignore. |

**The CSP alert in detail.** A Content Security Policy tells the browser which scripts, styles and
servers a page may use. If someone managed to get a script into a page (cross-site scripting), a
CSP would stop it from running, or from sending data to another site.

It matters for StudyMatch because the login token is kept in `sessionStorage`, where any script on
the page could read it. ZAP flagged it on the Vite development server, which never sends headers.
The production build would be served by a normal web server (for example nginx), and that's where
the fix belongs:

```
Content-Security-Policy: default-src 'self'; connect-src 'self'; frame-ancestors 'none'
X-Content-Type-Options: nosniff
```

`frame-ancestors 'none'` also fixes the clickjacking alert. We didn't add a deployment
configuration in this project, because we only run the app locally, so this stays as a known
limitation (below).

The API itself already sends `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY` and
`Cache-Control: no-store`, through Spring Security's defaults. That is why ZAP raised none of these
alerts for port 8080.

## 12.2 Manual security-oriented tests

We ran these by hand with `curl` against the running API, and in the browser for the two that
involve the frontend or Excel. The first five are also automated in the Postman collection
(folder "6. Security checks"), so they are repeated whenever the collection runs.

| Test | Expected behaviour | Observed behaviour | Conclusion |
|---|---|---|---|
| Call `GET /api/students` without a token | 401 and a JSON message asking to log in | `401`, "You need to log in to use StudyMatch." | Pass |
| Call `GET /api/students` with an invented token (`abc.def.ghi`) | 401, the token is rejected | `401` | Pass |
| Take a real teacher token, change its payload to `sub: admin` (keeping the old signature), call `GET /api/accounts` | 401, because the signature no longer matches | `401`. The same request with an unsigned token (`alg: none`) also gets `401`. | Pass: tokens can't be forged or edited |
| A teacher calls an admin endpoint (`GET /api/accounts`) | 403 | `403`, "Your account does not have permission for this action." | Pass |
| A teacher opens another teacher's project by changing the id in the URL (`GET /api/grouping-contexts/1` as `teacher2`) | 404, so the project is not even revealed | `404`, "Project 1 does not exist". Its group history and `DELETE` also give `404`. | Pass |
| A teacher who teaches AED but isn't in charge of it changes an AED grade (`PUT /api/academic-records/{id}/grade` as `teacher2`) | 403 | `403`, "Only the teacher in charge of AED or an administrator can do this" | Pass |
| A teacher creates a project for a course unit they don't teach (POO, as `teacher`) | 403 | `403`, "You do not teach POO: projects can only be made for the course units you teach" | Pass |
| Register a student named `<script>alert(1)</script><img src=x onerror=alert(2)>` and open the students list | Stored and shown as plain text; no script runs | Stored as typed and shown as text in the list. No alert appeared and no `<img>` element was created in the page. | Pass: React escapes the data |
| Export groups where a student is named `=HYPERLINK("http://example.com","Ana")` | The value starts with `'` and is shown as text, not run as a formula | The CSV cell is `'=HYPERLINK(...)`, so Excel shows it as text. The response also has `X-Content-Type-Options: nosniff`. | Pass |
| Log in with an existing username and a wrong password, then with an unknown username | The same message in both cases | Both give `401`, "Invalid username or password" | Pass: you can't find out which usernames exist |
| Search students with `q=' OR '1'='1` | No SQL injection; just no results | `200` with `[]` | Pass: queries use parameters |
| Call the API from another website (`Origin: http://evil.example`) | The browser doesn't let the other site read the answer | No `Access-Control-Allow-Origin` header in the response | Pass |

After the tests, we put the renamed student's name back to the original.

## Known limitations

- **The login token is in the browser's `sessionStorage`.** If the site ever had a cross-site
  scripting flaw, a script could read it. React escapes all data, which is why the `<script>` test
  above is harmless, and a CSP on the deployed frontend would add a second layer.
- **The frontend's security headers** (CSP, anti-clickjacking, `nosniff`) have to be set by the web
  server that serves the built frontend. The development server doesn't send them.
- **There is no limit on login attempts,** so passwords could be guessed by brute force. A real
  deployment should add rate limiting or a lockout.
- **The app must be served over HTTPS in production;** locally it runs over HTTP.
- **The demo accounts have public demo passwords.** Outside development, start without demo data
  (`DEMO_DATA=false`) and set a private `JWT_SECRET`.
- **ZAP only attacked `GET` requests and the login.** We covered the endpoints that change data
  with the manual tests above and with the JUnit integration tests, which check
  the role and ownership rules. Running the active scan on them would have filled the database with junk.
