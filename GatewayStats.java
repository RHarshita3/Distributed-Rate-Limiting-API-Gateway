package com.ratelimiter.gateway;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.atomic.AtomicLong;

public final class GatewayStats {
    private final AtomicLong incoming = new AtomicLong();
    private final AtomicLong allowed = new AtomicLong();
    private final AtomicLong rejected = new AtomicLong();
    private final AtomicLong delayed = new AtomicLong();
    private final AtomicLong backendProcessed = new AtomicLong();
    private final AtomicLong responseTimeTotalMs = new AtomicLong();
    private final Deque<String> logs = new ArrayDeque<>();

    public void incoming() { incoming.incrementAndGet(); }
    public void allowed() { allowed.incrementAndGet(); }
    public void rejected() { rejected.incrementAndGet(); }
    public void delayed() { delayed.incrementAndGet(); }
    public void backendProcessed() { backendProcessed.incrementAndGet(); }
    public void responseTime(long millis) { responseTimeTotalMs.addAndGet(millis); }
    public long incomingCount() { return incoming.get(); }
    public long allowedCount() { return allowed.get(); }
    public long rejectedCount() { return rejected.get(); }
    public long delayedCount() { return delayed.get(); }
    public long backendCount() { return backendProcessed.get(); }
    public long averageMs() { return backendProcessed.get() == 0 ? 0 : responseTimeTotalMs.get() / backendProcessed.get(); }

    public synchronized void log(String message) {
        if (logs.size() >= 40) logs.removeFirst();
        logs.addLast(message.replace('"', '\''));
    }

    public synchronized String logsJson() {
        return logs.stream().map(value -> "\"" + value + "\"").reduce((a, b) -> a + "," + b).orElse("");
    }
}