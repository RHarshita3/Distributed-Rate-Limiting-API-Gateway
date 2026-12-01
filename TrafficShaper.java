package com.ratelimiter.trafficshaper;

import java.util.concurrent.*;

/** Bounded FIFO shaper. One worker releases work at a controlled rate. */
public final class TrafficShaper implements AutoCloseable {
    private record Work<T>(Callable<T> callable, CompletableFuture<T> future) { }
    private final BlockingQueue<Work<?>> queue;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final long intervalMillis;
    private volatile boolean running = true;

    public TrafficShaper(int capacity, int requestsPerSecond) {
        if (capacity <= 0 || requestsPerSecond <= 0) throw new IllegalArgumentException("shaper values must be positive");
        queue = new ArrayBlockingQueue<>(capacity);
        intervalMillis = Math.max(1L, 1000L / requestsPerSecond);
        worker.submit(this::drain);
    }

    public <T> CompletableFuture<T> submit(Callable<T> callable) {
        CompletableFuture<T> future = new CompletableFuture<>();
        if (!queue.offer(new Work<>(callable, future))) {
            future.completeExceptionally(new RejectedExecutionException("traffic shaper queue is full"));
        }
        return future;
    }

    public int queueSize() { return queue.size(); }
    public int capacity() { return queue.remainingCapacity() + queue.size(); }

    private void drain() {
        while (running) {
            try {
                Work<?> work = queue.take();
                runWork(work);
                Thread.sleep(intervalMillis);
            } catch (InterruptedException ex) { Thread.currentThread().interrupt(); return; }
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> void runWork(Work<?> raw) {
        Work<T> work = (Work<T>) raw;
        try { work.future().complete(work.callable().call()); }
        catch (Exception ex) { work.future().completeExceptionally(ex); }
    }

    @Override public void close() { running = false; worker.shutdownNow(); }
}