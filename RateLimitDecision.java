package com.ratelimiter.coordinator;

public record RateLimitDecision(boolean allowed, double tokensRemaining, long retryAfterMillis) { }