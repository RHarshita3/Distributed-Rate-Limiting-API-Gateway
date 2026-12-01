package com.ratelimiter.config;

/** Central, command-line configurable defaults shared by every process. */
public record AppConfig(
        String host,
        int coordinatorPort,
        int backendPort,
        int gatewayPort,
        int dashboardPort,
        int bucketCapacity,
        double refillRate,
        int queueCapacity,
        int processingRate,
        int backendDelayMs,
        int socketTimeoutMs,
        int queueTimeoutMs) {

    public static AppConfig defaults() {
        return new AppConfig("127.0.0.1", 9000, 8081, 8080, 3000,
                10, 2.0, 20, 4, 120, 4000, 3500);
    }

    public AppConfig withGatewayPort(int port) {
        return new AppConfig(host, coordinatorPort, backendPort, port, dashboardPort,
                bucketCapacity, refillRate, queueCapacity, processingRate,
                backendDelayMs, socketTimeoutMs, queueTimeoutMs);
    }

    public AppConfig withBackendDelay(int delay) {
        return new AppConfig(host, coordinatorPort, backendPort, gatewayPort, dashboardPort,
                bucketCapacity, refillRate, queueCapacity, processingRate,
                delay, socketTimeoutMs, queueTimeoutMs);
    }

    public static int intArg(String[] args, String key, int fallback) {
        String value = valueArg(args, key, null);
        if (value == null) return fallback;
        try { return Integer.parseInt(value); }
        catch (NumberFormatException ex) { throw new IllegalArgumentException(key + " must be an integer"); }
    }

    public static double doubleArg(String[] args, String key, double fallback) {
        String value = valueArg(args, key, null);
        if (value == null) return fallback;
        try { return Double.parseDouble(value); }
        catch (NumberFormatException ex) { throw new IllegalArgumentException(key + " must be a number"); }
    }

    public static String valueArg(String[] args, String key, String fallback) {
        String prefix = "--" + key + "=";
        for (String arg : args) if (arg.startsWith(prefix)) return arg.substring(prefix.length());
        return fallback;
    }
}