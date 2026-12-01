# Viva Questions and Answers

1. **Why TCP?** TCP provides ordered, reliable byte-stream communication for each request-response connection.
2. **Why ServerSocket?** It listens on a port and creates a Socket for every accepted client.
3. **What does an ExecutorService do?** It reuses worker threads so many sockets can be handled concurrently.
4. **What is a token bucket?** A capacity-limited bucket whose tokens refill over time and are spent by requests.
5. **Why synchronize TokenBucket?** Multiple gateway request threads may inspect and consume one client bucket at the same time.
6. **Why is the coordinator separate?** Two gateway processes need one authoritative shared limit.
7. **What does a bounded queue solve?** It places a hard upper bound on waiting work and prevents unbounded memory growth.
8. **When is 429 returned?** When the shaper queue is full or cannot accept more work.
9. **When is 504 returned?** When waiting for permission or the backend exceeds the configured timeout.
10. **What happens if the coordinator fails?** The gateway returns 503 for new application requests and remains running.
11. **How are clients identified?** The `X-Client-Key` header is used; the socket IP is the fallback.
12. **Why have two gateway ports?** To demonstrate that gateway switching cannot bypass the central client limit.
13. **How is backend overload simulated?** The backend delay is configurable with `--delay`.
14. **What is a limitation?** Coordinator state is memory-only and is lost when it stops.
15. **How would you productionize it?** Add TLS, authentication, persistent/replicated coordinator state, health checks, and structured framing.