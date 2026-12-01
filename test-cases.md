# Test Cases

Run `mvn clean test package`, start the four servers, then run `java -cp target/classes com.ratelimiter.IntegrationTestLauncher`.

| ID | Setup | Action | Expected result |
|---|---|---|---|
| TC-01 | Coordinator, backend, gateway 1 | 5 requests at 250 ms | Successful JSON responses and backend counter increments. |
| TC-02 | Default bucket | 15 immediate requests | Token exhaustion is visible as delayed, timed-out, or rejected requests. |
| TC-03 | Default queue | 50 immediate requests | Queue is bounded; no unbounded memory growth; 429 is returned on overflow. |
| TC-04 | Two gateway ports | Same key alternates 8080/8082 | Coordinator sees one shared key and cannot be bypassed. |
| TC-05 | Backend `--delay=1000` | Burst requests | Queue and timeout metrics increase; backend remains bounded. |
| TC-06 | Stop coordinator | New gateway request | 503 response, then normal behavior after coordinator restart. |
| TC-07 | Stop backend | New gateway request | 504 response; gateway process stays alive. |

Observed results should be recorded after executing the test. The expected results above are specifications, not claims about an unexecuted run.