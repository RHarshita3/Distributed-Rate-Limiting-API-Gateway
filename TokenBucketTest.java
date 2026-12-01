package com.ratelimiter;

import com.ratelimiter.algorithms.TokenBucket;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TokenBucketTest {
    @Test void startsFullAndRejectsAfterCapacity() {
        TokenBucket bucket = new TokenBucket(2, 0.1);
        assertTrue(bucket.tryConsume());
        assertTrue(bucket.tryConsume());
        assertFalse(bucket.tryConsume());
    }

    @Test void refillsAfterWaiting() throws InterruptedException {
        TokenBucket bucket = new TokenBucket(1, 20);
        assertTrue(bucket.tryConsume());
        Thread.sleep(80);
        assertTrue(bucket.tryConsume());
    }
}