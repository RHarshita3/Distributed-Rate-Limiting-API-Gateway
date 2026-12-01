# Algorithm and Pseudocode

## Token bucket

For a client key `k`, maintain `tokens[k]`, `lastRefill[k]`, capacity `C`, and refill rate `r`. On each check, add `elapsedSeconds * r`, clamp to `C`, and consume one token when available. `TokenBucket` synchronizes both refill and consume so concurrent gateway requests cannot double-spend a token.

## Bounded traffic shaper

```text
submit(request):
  if queue.offer(request) is false: return QUEUE_FULL
  return WAITING

worker loop:
  request = queue.take()
  process request
  sleep(1000 / requestsPerSecond)
```

## Timeout path

When a request receives `LIMITED`, the gateway queues it and repeatedly asks the coordinator until its queue timeout. A successful retry goes to the backend. An expired retry produces 504. A full queue produces 429. A coordinator connection failure produces 503 immediately.