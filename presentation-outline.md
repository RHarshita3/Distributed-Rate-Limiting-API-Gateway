# Presentation Outline (12 slides)

1. **Title** — project name, student, course, and Java 17.
2. **Introduction** — why bursts harm backend availability.
3. **Problem statement** — uncontrolled concurrent traffic.
4. **Objectives** — distribute limits, shape queues, preserve backend health.
5. **Proposed architecture** — show the Mermaid topology and five processes.
6. **Networking concepts** — TCP, ports, sockets, concurrency, request-response.
7. **Token bucket** — capacity 10, refill 2/s, per-client key.
8. **Traffic shaping** — bounded FIFO queue, release rate, 429 and 504 paths.
9. **Implementation** — `ServerSocket`, `Socket`, executors, blocking queue, Java HTTP dashboard.
10. **Testing and results** — show actual output from the eight cases; label sample screenshots as illustrative.
11. **Applications and future scope** — internal APIs, labs, TLS, persistence, replication.
12. **Conclusion** — a shared coordinator prevents gateway hopping and protects the backend.