package com.ratelimiter;

import com.ratelimiter.trafficshaper.TrafficShaper;
import org.junit.jupiter.api.Test;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

class TrafficShaperTest {
    @Test void boundedQueueRejectsOverflow() throws Exception {
        try (TrafficShaper shaper = new TrafficShaper(1, 1)) {
            CompletableFuture<String> first = shaper.submit(() -> { Thread.sleep(300); return "first"; });
            CompletableFuture<String> second = shaper.submit(() -> "second");
            CompletableFuture<String> third = shaper.submit(() -> "third");
            assertEquals("first", first.get(2, TimeUnit.SECONDS));
            assertTrue(second.isDone() || third.isDone());
            assertTrue(second.isCompletedExceptionally() || third.isCompletedExceptionally());
        }
    }
}