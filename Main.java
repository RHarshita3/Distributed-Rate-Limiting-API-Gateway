package com.ratelimiter;

import com.ratelimiter.backend.BackendServer;
import com.ratelimiter.client.ClientSimulator;
import com.ratelimiter.config.AppConfig;
import com.ratelimiter.coordinator.RateLimitCoordinatorServer;
import com.ratelimiter.gateway.GatewayServer;
import com.ratelimiter.monitoring.DashboardServer;
import com.ratelimiter.util.Log;

/** Entry point for every process so the project is easy to launch from VS Code. */
public final class Main {
    private Main() { }
    public static void main(String[] args) throws Exception {
        if (args.length == 0) { usage(); return; }
        AppConfig defaults = AppConfig.defaults();
        switch (args[0].toLowerCase()) {
            case "coordinator" -> runCoordinator(defaults, args);
            case "backend" -> runBackend(defaults, args);
            case "gateway" -> runGateway(defaults, args);
            case "dashboard" -> runDashboard(defaults);
            case "client" -> ClientSimulator.run(defaults, args);
            case "integration-test" -> IntegrationTestLauncher.main(new String[0]);
            default -> usage();
        }
    }

    private static void runCoordinator(AppConfig config, String[] args) throws Exception {
        AppConfig configured = new AppConfig(config.host(), AppConfig.intArg(args, "port", config.coordinatorPort()), config.backendPort(), config.gatewayPort(), config.dashboardPort(),
                AppConfig.intArg(args, "capacity", config.bucketCapacity()), AppConfig.doubleArg(args, "refill", config.refillRate()), config.queueCapacity(), config.processingRate(), config.backendDelayMs(), config.socketTimeoutMs(), config.queueTimeoutMs());
        try (RateLimitCoordinatorServer server = new RateLimitCoordinatorServer(configured)) { server.start(); }
    }
    private static void runBackend(AppConfig config, String[] args) throws Exception {
        try (BackendServer server = new BackendServer(config.withBackendDelay(AppConfig.intArg(args, "delay", config.backendDelayMs())))) { server.start(); }
    }
    private static void runGateway(AppConfig config, String[] args) throws Exception {
        AppConfig configured = config.withGatewayPort(AppConfig.intArg(args, "port", config.gatewayPort()));
        try (GatewayServer server = new GatewayServer(configured)) { server.start(); }
    }
    private static void runDashboard(AppConfig config) throws Exception {
        try (DashboardServer server = new DashboardServer(config)) { server.start(); Thread.currentThread().join(); }
    }
    private static void usage() {
        Log.info("MAIN", "Usage: java -cp target/classes com.ratelimiter.Main coordinator|backend|gateway|dashboard|client|integration-test");
        Log.info("MAIN", "Defaults: coordinator=9000 backend=8081 gateway1=8080 gateway2=8082 dashboard=3000");
    }
}