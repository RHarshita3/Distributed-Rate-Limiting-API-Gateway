package com.ratelimiter.gateway;

import com.ratelimiter.config.AppConfig;
import com.ratelimiter.coordinator.CoordinatorClient;
import com.ratelimiter.coordinator.RateLimitDecision;
import com.ratelimiter.trafficshaper.TrafficShaper;
import com.ratelimiter.util.Log;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;

/** HTTP-speaking edge gateway backed by raw Java TCP sockets. */
public final class GatewayServer implements AutoCloseable {
    private final AppConfig config;
    private final CoordinatorClient coordinator;
    private final BackendClient backend;
    private final TrafficShaper shaper;
    private final GatewayStats stats = new GatewayStats();
    private final ExecutorService workers = Executors.newCachedThreadPool();
    private volatile boolean running;
    private ServerSocket serverSocket;

    public GatewayServer(AppConfig config) {
        this.config = config;
        coordinator = new CoordinatorClient(config);
        backend = new BackendClient(config);
        shaper = new TrafficShaper(config.queueCapacity(), config.processingRate());
    }

    public void start() throws IOException {
        serverSocket = new ServerSocket(config.gatewayPort());
        running = true;
        Log.info("GATEWAY-" + config.gatewayPort(), "HTTP gateway listening on port " + config.gatewayPort());
        while (running) {
            try {
                Socket client = serverSocket.accept();
                workers.submit(() -> handle(client));
            } catch (SocketException ex) {
                if (running) Log.error("GATEWAY", "accept failed", ex);
            } catch (IOException ex) {
                if (running) Log.error("GATEWAY", "accept failed", ex);
            }
        }
    }

    private void handle(Socket socket) {
        long started = System.currentTimeMillis();
        stats.incoming();
        try (socket; BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
             OutputStream output = socket.getOutputStream()) {
            socket.setSoTimeout(config.socketTimeoutMs());
            String requestLine = reader.readLine();
            if (requestLine == null) return;
            String[] requestParts = requestLine.split(" ");
            if (requestParts.length < 2 || !"GET".equals(requestParts[0])) {
                stats.rejected(); writeHttp(output, 400, "{\"error\":\"only GET is supported\"}"); return;
            }
            String path = requestParts[1];
            String clientKey = readClientKey(reader, socket);
            if ("/metrics".equals(path)) { writeHttp(output, 200, metricsJson()); return; }

            RateLimitDecision decision;
            try { decision = coordinator.check(clientKey); }
            catch (IOException ex) { stats.rejected(); stats.log("COORDINATOR_UNAVAILABLE " + clientKey); writeHttp(output, 503, "{\"error\":\"rate coordinator unavailable\"}"); return; }
            if (!decision.allowed()) { stats.delayed(); stats.log("DELAY " + clientKey + " retry=" + decision.retryAfterMillis() + "ms"); }
            else { stats.allowed(); stats.log("ALLOW " + clientKey + " path=" + path); }

            Callable<String> work = () -> {
                if (!decision.allowed() && !coordinator.awaitPermission(clientKey, config.queueTimeoutMs()))
                    throw new TimeoutException("rate-limit wait expired");
                return backend.forward(path, clientKey);
            };
            CompletableFuture<String> future = shaper.submit(work);
            try {
                String body = future.get(config.queueTimeoutMs() + config.socketTimeoutMs(), TimeUnit.MILLISECONDS);
                stats.backendProcessed();
                long duration = System.currentTimeMillis() - started;
                stats.responseTime(duration);
                writeHttp(output, 200, body);
            } catch (ExecutionException ex) {
                stats.rejected();
                int status = ex.getCause() instanceof RejectedExecutionException ? 429 : 504;
                stats.log((status == 429 ? "QUEUE_FULL " : "TIMEOUT ") + clientKey);
                writeHttp(output, status, "{\"error\":\"" + (status == 429 ? "traffic queue full" : "request timed out") + "\"}");
            } catch (TimeoutException ex) {
                stats.rejected(); writeHttp(output, 504, "{\"error\":\"gateway timeout\"}");
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                stats.rejected();
                writeHttp(output, 503, "{\"error\":\"request interrupted\"}");
            }
        } catch (IOException ex) { if (running) Log.error("GATEWAY", "request failed", ex); }
    }

    private static String readClientKey(BufferedReader reader, Socket socket) throws IOException {
        String clientKey = "ip-" + socket.getInetAddress().getHostAddress();
        String header;
        while ((header = reader.readLine()) != null && !header.isEmpty()) {
            int separator = header.indexOf(':');
            if (separator > 0 && "X-Client-Key".equalsIgnoreCase(header.substring(0, separator).trim()))
                clientKey = header.substring(separator + 1).trim();
        }
        return clientKey.isBlank() ? "anonymous" : clientKey;
    }

    private void writeHttp(OutputStream output, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        String reason = status == 200 ? "OK" : status == 400 ? "Bad Request" : status == 429 ? "Too Many Requests" : status == 503 ? "Service Unavailable" : "Gateway Timeout";
        String headers = "HTTP/1.1 " + status + " " + reason + "\r\nContent-Type: application/json\r\nContent-Length: " + bytes.length + "\r\nConnection: close\r\n\r\n";
        output.write(headers.getBytes(StandardCharsets.UTF_8)); output.write(bytes); output.flush();
    }

    public String metricsJson() {
        return "{\"gatewayPort\":" + config.gatewayPort() + ",\"incoming\":" + stats.incomingCount() +
                ",\"allowed\":" + stats.allowedCount() + ",\"rejected\":" + stats.rejectedCount() +
                ",\"delayed\":" + stats.delayedCount() + ",\"backendProcessed\":" + stats.backendCount() +
                ",\"averageResponseMs\":" + stats.averageMs() + ",\"queueLength\":" + shaper.queueSize() +
                ",\"queueCapacity\":" + shaper.capacity() + ",\"logs\":[" + stats.logsJson() + "]}";
    }

    @Override public void close() { running = false; try { if (serverSocket != null) serverSocket.close(); } catch (IOException ignored) { } workers.shutdownNow(); shaper.close(); }
}