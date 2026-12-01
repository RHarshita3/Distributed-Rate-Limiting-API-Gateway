# Project Report: Distributed Rate-Limiting API Gateway & Traffic Shaper

## Abstract

This project presents a Java socket-based gateway that protects a backend from bursts by combining a distributed token bucket with bounded traffic shaping. Two gateway processes use a central TCP coordinator, making the client limit consistent across network entry points. A Java dashboard exposes observable counters. Results in this report template must be completed from an actual run; no experimental values are invented here.

## Introduction and problem statement

Backend services can become unavailable when many clients connect at once. A gateway should distinguish permitted traffic from temporary overload, delay safe work, and reject excess work predictably. This project studies those decisions using standard Java TCP sockets rather than a web framework.

## Objectives

1. Implement concurrent TCP client-server communication.
2. Enforce a configurable token bucket per client key.
3. Share rate-limit state between two gateway instances.
4. Shape bursts with a bounded queue and timeout.
5. Measure allowed, delayed, rejected, backend, queue, and latency statistics.
6. Provide reproducible Java tests and local VS Code commands.

## Existing and proposed systems

An unprotected server accepts all work and can exhaust resources. The proposed system inserts two independently runnable gateways, a central coordinator, and a controlled queue before the backend.

## Requirements

Hardware: any modern computer with at least 4 GB RAM. Software: JDK 17+, Maven 3.8+, VS Code, Java Extension Pack. Runtime ports are 9000, 8081, 8080, 8082, and 3000.

## System architecture

```mermaid
flowchart TB
  client[Client simulator] --> gw1[Gateway 1]
  client --> gw2[Gateway 2]
  gw1 --> coord[Central token coordinator]
  gw2 --> coord
  gw1 --> shape1[Bounded shaper]
  gw2 --> shape2[Bounded shaper]
  shape1 --> backend[Java backend]
  shape2 --> backend
  dashboard[Java dashboard] --> gw1
  dashboard --> gw2
```

### Use-case diagram

```mermaid
flowchart LR
  student((Student)) --> start[Start services]
  student --> burst[Send normal or burst traffic]
  student --> observe[Observe dashboard]
  gateway((Gateway)) --> limit[Ask shared coordinator]
  coordinator((Coordinator)) --> limit
```

### Data-flow diagram

```mermaid
flowchart LR
  A[HTTP request] --> B[Client key extraction]
  B --> C{Token available?}
  C -->|yes| D[Bounded queue]
  C -->|no| E[Wait and retry]
  E --> D
  D --> F[Backend response]
  D --> G[429/504 on capacity or timeout]
```

## Module descriptions

`ClientSimulator` generates traffic. `GatewayServer` reads an HTTP request from a socket, uses `CoordinatorClient`, and calls `BackendClient` through `TrafficShaper`. `RateLimitCoordinatorServer` owns `TokenBucket` objects. `BackendServer` simulates work. `DashboardServer` aggregates `/metrics`.

## Algorithm and implementation

The token bucket starts full at 10 tokens, refills at 2 tokens per second, and consumes one token for each permitted request. `ConcurrentHashMap` stores per-key buckets and each bucket synchronizes its critical section. `ArrayBlockingQueue` gives the shaper a fixed upper bound. `ExecutorService` handles concurrent sockets.

## Testing and results

Automated unit tests cover token consumption/refill and bounded queue overflow. `IntegrationTestLauncher` dispatches normal, rate-limit, and multi-gateway scenarios. **Insert actual console output and measured values here after execution.** The README's test table contains illustrative expected behaviors only.

## Advantages, limitations, applications

Advantages include no framework dependency, visible TCP messages, shared limits across gateways, and deterministic failure responses. Limitations are in-memory coordinator state, line protocols, no encryption, and no persistent metrics. Applications include teaching labs, internal API protection, proxy prototypes, and controlled load testing.

## Future scope and conclusion

TLS, persistent coordination, authentication, health checks, WebSocket telemetry, and replicated coordinators are natural extensions. The completed design demonstrates how concurrency, request-response sockets, rate limiting, and traffic shaping work together to protect a service.

## References

1. Oracle Java SE 17 API documentation: `java.net`, `java.util.concurrent`.
2. Andrew S. Tanenbaum, *Computer Networks*, transport-layer concepts.
3. RFC 6585, Additional HTTP Status Codes (429 Too Many Requests).