package com.ratelimiter.algorithms;

/** Thread-safe token bucket. Tokens refill continuously, capped at capacity. */
public final class TokenBucket {
    private final int capacity;
    private final double refillRatePerSecond;
    private double tokens;
    private long lastRefillNanos;

    public TokenBucket(int capacity, double refillRatePerSecond) {
        if (capacity <= 0 || refillRatePerSecond <= 0) throw new IllegalArgumentException("bucket values must be positive");
        this.capacity = capacity;
        this.refillRatePerSecond = refillRatePerSecond;
        this.tokens = capacity;
        this.lastRefillNanos = System.nanoTime();
    }

    public synchronized boolean tryConsume() {
        refill();
        if (tokens < 1.0) return false;
        tokens -= 1.0;
        return true;
    }

    public synchronized double availableTokens() {
        refill();
        return tokens;
    }

    public long retryAfterMillis() {
        return Math.max(1L, (long) Math.ceil(1000.0 / refillRatePerSecond));
    }

    private void refill() {
        long now = System.nanoTime();
        double elapsedSeconds = (now - lastRefillNanos) / 1_000_000_000.0;
        if (elapsedSeconds > 0) {
            tokens = Math.min(capacity, tokens + elapsedSeconds * refillRatePerSecond);
            lastRefillNanos = now;
        }
    }
}