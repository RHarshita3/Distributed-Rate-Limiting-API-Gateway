# Distributed Rate-Limiting API Gateway & Traffic Shaper

## 1. Introduction

This is a complete Java 17 computer-networks project that implements a distributed API gateway with raw `ServerSocket`/`Socket` communication. Two gateway instances consult one central TCP rate-limit coordinator, shape bursts through bounded queues, and forward permitted traffic to a deliberately independent backend server.

The project is intentionally dependency-light and beginner-friendly: Maven manages the build, Java's standard networking and concurrency APIs implement the runtime, and a small Java HTTP server hosts the monitoring dashboard.

## 2. Problem statement and objectives

Uncontrolled bursts can exhaust backend threads and make a service unavailable. The objective is to protect the backend while keeping legitimate requests responsive. The system demonstrates TCP client-server communication, concurrent connections, distributed state, request-response framing, token buckets, bounded queues, timeouts, and failure handling.

## 3. Proposed architecture

```mermaid
flowchart LR
  C[Client Simulator] -->|HTTP over TCP| G1[Gateway 1 :8080]
  C2[Second Client] -->|HTTP over TCP| G2[Gateway 2 :8082]
  G1 -->|CHECK client key| R[Rate Coordinator :9000]
  G2 -->|CHECK client key| R
  G1 --> Q1[Bounded Traffic Shaper]
  G2 --> Q2[Bounded Traffic Shaper]
  Q1 --> B[Backend :8081]
  Q2 --> B
  D[Dashboard :3000] -->|/metrics| G1
  D -->|/metrics| G2
```

**Startup order:** coordinator → backend → gateway 1 → gateway 2 → dashboard. The same client key consumes the same bucket regardless of which gateway it uses.

## 4. Modules

| Module | Main classes | Responsibility |
|---|---|---|
| Client simulator | `client.ClientSimulator` | Sends normal, burst, and multi-client HTTP requests; prints status, latency, and response. |
| API gateway | `gateway.GatewayServer` | Accepts concurrent HTTP sockets, reads `X-Client-Key`, consults coordinator, shapes traffic, and returns HTTP responses. |
| Coordinator | `coordinator.RateLimitCoordinatorServer` | Central TCP token-bucket state shared by all gateways. |
| Traffic shaper | `trafficshaper.TrafficShaper` | Bounded FIFO queue with controlled release rate and overflow rejection. |
| Backend | `backend.BackendServer` | Separate TCP server with configurable processing delay and request counter. |
| Monitoring | `monitoring.DashboardServer` | Java HTTP server for static dashboard and aggregated gateway metrics. |

## 5. Token Bucket algorithm

Each client key maps to a synchronized bucket. The default bucket has capacity 10 and refills at 2 tokens/second. A request consumes one token. If no token is available, the coordinator responds `LIMITED` with a retry delay. The gateway places the request into its bounded shaper and retries the coordinator until the queue timeout. This provides a delayed path without permitting a second gateway to bypass the shared limit.

Pseudocode:

```text
on CHECK(clientKey):
  bucket = sharedBuckets.computeIfAbsent(clientKey)
  refill bucket using elapsed time, capped at capacity
  if bucket.tokens >= 1:
      bucket.tokens -= 1
      return ALLOWED
  return LIMITED with retryAfter = 1000 / refillRate
```

## 6. Traffic shaping and failure behavior

Each gateway has a bounded `ArrayBlockingQueue`. A single worker releases jobs at the configured processing rate. Full queues return HTTP 429. A request waiting longer than the queue timeout returns HTTP 504. If the coordinator is unavailable, the gateway returns HTTP 503 without crashing. Invalid methods return HTTP 400. The backend can be slowed with `--delay=500` to show overload protection.

## 7. Technology and requirements

- Java 17 or newer
- Maven 3.8+
- Visual Studio Code with Extension Pack for Java and Maven for Java
- No Python, Flask, Django, FastAPI, Spring Boot, Docker, or mandatory external runtime

## 8. Installation and VS Code setup

1. Install a JDK 17+ and Maven, then verify `java -version` and `mvn -version`.
2. Open this folder in VS Code.
3. Install **Extension Pack for Java** and **Maven for Java**.
4. Build and run the tests:

```bash
mvn clean test package
```

## 9. Exact run commands

Use separate VS Code terminals from the project root.

```bash
# Terminal 1
mvn exec:java -Dexec.mainClass=com.ratelimiter.Main -Dexec.args="coordinator"

# Terminal 2
mvn exec:java -Dexec.mainClass=com.ratelimiter.Main -Dexec.args="backend --delay=120"

# Terminal 3
mvn exec:java -Dexec.mainClass=com.ratelimiter.Main -Dexec.args="gateway --port=8080"

# Terminal 4
mvn exec:java -Dexec.mainClass=com.ratelimiter.Main -Dexec.args="gateway --port=8082"

# Terminal 5
mvn exec:java -Dexec.mainClass=com.ratelimiter.Main -Dexec.args="dashboard"

# Terminal 6: normal traffic
mvn exec:java -Dexec.mainClass=com.ratelimiter.Main -Dexec.args="client --gateway=8080 --requests=5 --interval=250 --client=normal"
```

The `exec-maven-plugin` is already configured in `pom.xml`. If you prefer not to use it, run the compiled classes directly:

```bash
java -cp target/classes com.ratelimiter.Main coordinator
java -cp target/classes com.ratelimiter.Main backend --delay=120
java -cp target/classes com.ratelimiter.Main gateway --port=8080
```

The provided `run.sh` and `run.bat` build and test the project, then print the direct Java launch commands.

Dashboard: http://localhost:3000. The dashboard burst control dispatches real HTTP requests alternately through both gateway instances. Gateway metrics: http://localhost:8080/metrics and http://localhost:8082/metrics.

## 10. Test scenarios

```bash
mvn test
java -cp target/classes com.ratelimiter.IntegrationTestLauncher
```

| Test | Command / action | Expected observation |
|---|---|---|
| 1 Normal traffic | `client --requests=5 --interval=250` | Five successful backend responses, subject to current server state. |
| 2 Rate enforcement | `client --requests=15 --interval=0` | Initial tokens pass; later requests are delayed or return 504/429 depending on queue timing. |
| 3 Burst | `client --requests=50 --interval=0` | Queue depth rises; bounded overflow returns 429 rather than overload the backend. |
| 4 Multiple clients | `client --clients=4 --requests=10` | Concurrent connection logs from multiple client keys. |
| 5 Distributed | Send same `--client=shared-key` to ports 8080 and 8082 | Both gateways consume one coordinator-owned bucket. |
| 6 Slow backend | Start backend `--delay=1000` then burst | Gateway queue grows and timeout behavior becomes visible. |
| 7 Queue overflow | Burst 50 requests with a slow backend | HTTP 429 responses identify a full shaper queue. |
| 8 Server failure | Stop coordinator or backend | Gateway returns 503/504 and remains available for later recovery. |

The table describes expected behavior, not an invented run result. Record actual results from your own execution for a submission.

## 11. Stopping servers

Press `Ctrl+C` in each terminal. On Windows, use `Ctrl+C` or `taskkill /F /IM java.exe` only if you have no other Java processes. On Linux/macOS, use `pkill -f com.ratelimiter.Main` if needed.

## 12. Limitations and future enhancements

This teaching implementation uses a line-based protocol and in-memory coordinator state, so it is not a production HTTP proxy or persistent distributed store. Future work could add TLS, persistent coordination, health checks, structured JSON framing, authentication, dashboard WebSockets, and a replicated coordinator quorum.

## 13. Conclusion

The project turns core networking ideas into observable behavior: raw TCP sockets connect each process, executor pools handle concurrency, one coordinator enforces a shared limit, and bounded traffic shapers protect a slow backend. The dashboard and Java-only integration launcher make the behavior easy to demonstrate in VS Code.