package com.ratelimiter.coordinator;

import com.ratelimiter.algorithms.TokenBucket;
import com.ratelimiter.config.AppConfig;
import com.ratelimiter.util.Log;

import java.io.*;
import java.net.ServerSocket;
import java.net.SocketException;
import java.net.Socket;
import java.util.Map;
import java.util.concurrent.*;

/** Central TCP service. Multiple gateway processes share this in-memory state. */
public final class RateLimitCoordinatorServer implements AutoCloseable {
    private final AppConfig config;
    private final Map<String, TokenBucket> buckets = new ConcurrentHashMap<>();
    private final ExecutorService workers = Executors.newCachedThreadPool();
    private volatile boolean running;
    private ServerSocket serverSocket;

    public RateLimitCoordinatorServer(AppConfig config) { this.config = config; }

    public void start() throws IOException {
        serverSocket = new ServerSocket(config.coordinatorPort());
        running = true;
        Log.info("COORDINATOR", "TCP token coordinator listening on port " + config.coordinatorPort());
        while (running) {
            try {
                Socket client = serverSocket.accept();
                workers.submit(() -> handle(client));
            } catch (SocketException ex) {
                if (running) Log.error("COORDINATOR", "accept failed", ex);
            } catch (IOException ex) {
                if (running) Log.error("COORDINATOR", "accept failed", ex);
            }
        }
    }

    private void handle(Socket socket) {
        try (socket; BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
             PrintWriter writer = new PrintWriter(new OutputStreamWriter(socket.getOutputStream()), true)) {
            socket.setSoTimeout(config.socketTimeoutMs());
            String command = reader.readLine();
            if (command == null) return;
            String[] parts = command.split("\\|", 2);
            if ("CHECK".equals(parts[0]) && parts.length == 2 && !parts[1].isBlank()) {
                TokenBucket bucket = buckets.computeIfAbsent(parts[1], ignored ->
                        new TokenBucket(config.bucketCapacity(), config.refillRate()));
                boolean allowed = bucket.tryConsume();
                writer.println((allowed ? "ALLOWED" : "LIMITED") + "|" +
                        String.format("%.2f", bucket.availableTokens()) + "|" + bucket.retryAfterMillis());
                Log.info("COORDINATOR", (allowed ? "ALLOW " : "LIMIT ") + parts[1]);
            } else if ("SNAPSHOT".equals(parts[0])) {
                writer.println("CLIENTS|" + buckets.size() + "|CAPACITY|" + config.bucketCapacity() +
                        "|REFILL|" + config.refillRate());
            } else {
                writer.println("ERROR|invalid command");
            }
        } catch (IOException ex) {
            if (running) Log.error("COORDINATOR", "client connection failed", ex);
        }
    }

    @Override public void close() {
        running = false;
        try { if (serverSocket != null) serverSocket.close(); } catch (IOException ignored) { }
        workers.shutdownNow();
    }
}