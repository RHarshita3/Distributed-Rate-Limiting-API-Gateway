package com.ratelimiter.monitoring;

import com.ratelimiter.config.AppConfig;
import com.ratelimiter.util.Log;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Map;
import java.util.concurrent.*;

/** Lightweight Java HTTP server for the static dashboard and aggregated live stats. */
public final class DashboardServer implements AutoCloseable {
    private final AppConfig config;
    private final ExecutorService burstExecutor = Executors.newFixedThreadPool(8);
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(2)).build();
    private HttpServer server;
    public DashboardServer(AppConfig config) { this.config = config; }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(config.dashboardPort()), 0);
        server.createContext("/api/stats", this::stats);
        server.createContext("/api/burst", this::burst);
        server.createContext("/", this::staticFile);
        server.setExecutor(Executors.newFixedThreadPool(6));
        server.start();
        Log.info("DASHBOARD", "monitoring console on http://localhost:" + config.dashboardPort());
    }

    private void stats(HttpExchange exchange) throws IOException {
        String gateway1 = fetch("http://" + config.host() + ":" + config.gatewayPort() + "/metrics");
        String gateway2 = fetch("http://" + config.host() + ":8082/metrics");
        String body = "{\"coordinatorPort\":" + config.coordinatorPort() + ",\"backendPort\":" + config.backendPort() +
                ",\"gateway1\":" + gateway1 + ",\"gateway2\":" + gateway2 + "}";
        send(exchange, 200, "application/json", body);
    }

    /** Dispatches real HTTP requests through both gateway instances for dashboard demonstrations. */
    private void burst(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            send(exchange, 405, "application/json", "{\"error\":\"GET required\"}");
            return;
        }
        Map<String, String> params = new java.util.HashMap<>();
        String query = exchange.getRequestURI().getRawQuery();
        if (query != null) {
            for (String pair : query.split("&")) {
                String[] parts = pair.split("=", 2);
                if (parts.length == 2) params.put(URLDecoder.decode(parts[0], StandardCharsets.UTF_8), URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
            }
        }
        int count;
        try { count = Integer.parseInt(params.getOrDefault("count", "10")); }
        catch (NumberFormatException ex) { count = -1; }
        String client = params.getOrDefault("client", "dashboard-client");
        if (count < 1 || count > 50 || !client.matches("[A-Za-z0-9._-]{1,64}")) {
            send(exchange, 400, "application/json", "{\"error\":\"count must be 1-50 and client ID may contain letters, numbers, dot, underscore or hyphen\"}");
            return;
        }
        for (int i = 0; i < count; i++) {
            final int port = (i % 2 == 0) ? config.gatewayPort() : 8082;
            burstExecutor.submit(() -> {
                HttpRequest request = HttpRequest.newBuilder(URI.create("http://" + config.host() + ":" + port + "/api/demo"))
                        .timeout(java.time.Duration.ofSeconds(8)).header("X-Client-Key", client).GET().build();
                try { httpClient.send(request, HttpResponse.BodyHandlers.discarding()); }
                catch (Exception ex) { Log.error("DASHBOARD", "burst request to gateway " + port + " failed", ex); }
            });
        }
        send(exchange, 202, "application/json", "{\"accepted\":" + count + ",\"client\":\"" + client + "\",\"gateways\":[" + config.gatewayPort() + ",8082]}");
    }

    private String fetch(String url) {
        try { return HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create(url)).GET().build(), HttpResponse.BodyHandlers.ofString()).body(); }
        catch (Exception ex) { return "{\"status\":\"offline\"}"; }
    }

    private void staticFile(HttpExchange exchange) throws IOException {
        String requested = exchange.getRequestURI().getPath();
        if (requested.equals("/")) requested = "/index.html";
        Path file = Paths.get("dashboard", requested.substring(1)).normalize();
        if (!file.startsWith(Paths.get("dashboard").toAbsolutePath().normalize()) && !file.startsWith(Paths.get("dashboard").normalize())) { send(exchange, 403, "text/plain", "forbidden"); return; }
        if (!Files.exists(file) || Files.isDirectory(file)) { send(exchange, 404, "text/plain", "not found"); return; }
        String type = requested.endsWith(".css") ? "text/css" : requested.endsWith(".js") ? "text/javascript" : "text/html";
        send(exchange, 200, type, Files.readString(file));
    }

    private static void send(HttpExchange exchange, int status, String contentType, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType + "; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream output = exchange.getResponseBody()) { output.write(bytes); }
    }
    @Override public void close() { if (server != null) server.stop(0); burstExecutor.shutdownNow(); }
}