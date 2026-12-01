package com.ratelimiter.util;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public final class Log {
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")
            .withZone(ZoneId.systemDefault());

    private Log() { }

    public static synchronized void info(String component, String message) {
        System.out.printf("%s %-16s %s%n", FORMATTER.format(Instant.now()), "[" + component + "]", message);
    }

    public static synchronized void error(String component, String message, Exception exception) {
        System.err.printf("%s %-16s ERROR %s (%s)%n", FORMATTER.format(Instant.now()), "[" + component + "]",
                message, exception.getMessage());
    }
}