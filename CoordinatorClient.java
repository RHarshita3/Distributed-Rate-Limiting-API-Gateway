package com.ratelimiter.coordinator;

import com.ratelimiter.config.AppConfig;

import java.io.*;
import java.net.Socket;

/** Gateway-side TCP client; a new request/response is deliberately visible on the wire. */
public final class CoordinatorClient {
    private final AppConfig config;

    public CoordinatorClient(AppConfig config) { this.config = config; }

    public RateLimitDecision check(String clientKey) throws IOException {
        try (Socket socket = new Socket(config.host(), config.coordinatorPort())) {
            socket.setSoTimeout(config.socketTimeoutMs());
            PrintWriter writer = new PrintWriter(new OutputStreamWriter(socket.getOutputStream()), true);
            writer.println("CHECK|" + clientKey.replace('|', '_'));
            String response = new BufferedReader(new InputStreamReader(socket.getInputStream())).readLine();
            if (response == null) throw new IOException("coordinator closed connection");
            String[] parts = response.split("\\|");
            if (parts.length < 3 || !("ALLOWED".equals(parts[0]) || "LIMITED".equals(parts[0])))
                throw new IOException("invalid coordinator response: " + response);
            return new RateLimitDecision("ALLOWED".equals(parts[0]), Double.parseDouble(parts[1]), Long.parseLong(parts[2]));
        }
    }

    public boolean awaitPermission(String clientKey, long timeoutMillis) throws IOException, InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMillis;
        while (System.currentTimeMillis() < deadline) {
            RateLimitDecision decision = check(clientKey);
            if (decision.allowed()) return true;
            Thread.sleep(Math.min(decision.retryAfterMillis(), Math.max(1, deadline - System.currentTimeMillis())));
        }
        return false;
    }
}