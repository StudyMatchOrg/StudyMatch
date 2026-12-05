# Performance tests with Apache JMeter

Brief section 8.

Test plan: [`quality/jmeter/studymatch-group-generation.jmx`](../../quality/jmeter/studymatch-group-generation.jmx)

## Operation tested and why

**Group generation** (`POST /api/grouping-contexts/{id}/group-sets`) for the demo project
(23 students, groups of 5), followed by reading the generated groups
(`GET /api/group-sets/{id}`).

- It is the main feature of Sprint 3 and the operation the lecturer will use in the demo.
- It is the heaviest request of the application: it calculates the profile of every student
  in the project, runs the balanced strategy (many swap evaluations) and the random comparison,
  and writes a new generation with its groups, members and explanation to MySQL.
- Reading the generated groups shows how the read side behaves while generations are written.

Each virtual user is a teacher who logs in once and then repeats: generate groups, read them.

## How to run it

1. Start MySQL and the backend with demo data (see the README), on a quiet machine (close
   other programs; do not run the frontend or an IDE build at the same time).
2. Install Apache JMeter 5.6 (needs Java, which the project already uses).
3. From the `quality/jmeter` folder run:

```
jmeter -n -t studymatch-group-generation.jmx -Jusers=1 -Jrampup=1 -Jloops=30 -l baseline.jtl -e -o baseline-report
jmeter -n -t studymatch-group-generation.jmx -Jusers=25 -Jrampup=10 -Jloops=10 -l load.jtl -e -o load-report
```

   On Windows the command is `jmeter.bat`, in the `bin` folder of JMeter (e.g.
   `C:\apache-jmeter-5.6.3\bin\jmeter.bat -n -t studymatch-group-generation.jmx ...`).
4. Open `baseline-report/index.html` and `load-report/index.html`. The "Statistics" table has
   every metric below (use the 95th percentile column for p95).
5. Keep the two `.jtl` files and screenshots of the two Statistics tables in
   `quality/jmeter/results/` (the HTML report folders can stay out of Git).

## Experiments

| | Baseline | Load |
|---|---|---|
| Virtual users | 1 | 25 |
| Ramp-up | 1 s | 10 s |
| Iterations per user | 30 | 10 |
| Requests in total | 60 (+1 login) | 500 (+25 logins) |
| Endpoints | generate groups, read groups | generate groups, read groups |

## Results

Times in milliseconds. Login requests are not included.

| Metric | Baseline: generate | Baseline: read | Load: generate | Load: read |
|---|---|---|---|---|
| Average response time | 138.27 | 34.33 | 265.31 | 39.08 |
| Median response time | 121 | 29 | 229 | 30 |
| p95 response time | 257.70 | 90.75 | 531.65 | 87.45 |
| Throughput (requests/s) | 5.63 | 6.04 | 22.18 | 22.81 |
| Error rate | 0% | 0% | 0% | 0% |

Machine used: Intel Core i5-1135G7 @ 2.40 GHz, 16 GB RAM, Windows 11 Home.

## Interpretation

- **Response time.** Under load, group generation is about twice as slow as in the baseline
  (average 138 to 265 ms, p95 258 to 532 ms). The p95 is still below 1 second, which is
  acceptable for a teacher clicking "Generate groups". Reading the groups barely changed
  (average 34 to 39 ms).
- **Throughput.** Generation throughput grew from 5.6 to 22.2 requests/s, about 4 times.
  These runs do not show where the server reaches its limit: with a 10 s ramp-up and only
  10 iterations, the first users finish before the last ones start. The load run lasted about
  12 s with, on average, only 7 to 8 requests in progress at the same time, not 25. A longer
  run would be needed to find the limit.
- **Errors.** No errors in either run.
- **Slowest part.** Generation is much slower than reading and is the request that degrades
  under load. It calculates the profiles, runs the strategies and writes the result to the
  database. These measurements do not separate those three steps, so the server would need
  to be profiled to know which one dominates (input for issue #89).
- **Limitations.** JMeter, the backend and MySQL ran on the same computer, and each test was
  run only once.