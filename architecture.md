# Architecture Notes

The project is a five-process topology: one coordinator, one backend, two independent gateways, and one dashboard. Gateway processes do not share Java memory. They share client-limit state only through the coordinator TCP protocol.

```mermaid
sequenceDiagram
    participant C as Client
    participant G as Gateway
    participant R as Coordinator
    participant Q as Shaper
    participant B as Backend
    C->>G: GET /api/demo + X-Client-Key
    G->>R: CHECK|client-key
    R-->>G: ALLOWED or LIMITED
    G->>Q: enqueue request
    Q->>B: REQUEST|path|client-key
    B-->>Q: OK|JSON response
    Q-->>G: response
    G-->>C: HTTP 200 / 429 / 503 / 504
```

The gateway's `/metrics` endpoint is intentionally outside the rate-limited application path so the Java dashboard can observe the system without consuming user tokens.