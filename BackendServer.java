package com.ratelimiter.backend;

import com.ratelimiter.config.AppConfig;
import com.ratelimiter.util.Log;

import java.io.*;
import java.net.ServerSocket;
import java.net.SocketException;
import java.net.Socket;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/** Slow, independent backend used to demonstrate protection from overload. */
public final class BackendServer implements AutoCloseable {
    private final AppConfig config;
    private final ExecutorService workers = Executors.newFixedThreadPool(12);
    private final AtomicLong processed = new AtomicLong();
    private volatile boolean running;
    private ServerSocket serverSocket;

    public BackendServer(AppConfig config) { this.config = config; }

    public void start() throws IOException {
        serverSocket = new ServerSocket(config.backendPort());
        running = true;
        Log.info("BACKEND", "sample backend listening on port " + config.backendPort());
        while (running) {
            try {
                Socket client = serverSocket.accept();
                workers.submit(() -> handle(client));
            } catch (SocketException ex) {
                if (running) Log.error("BACKEND", "accept failed", ex);
            } catch (IOException ex) {
                if (running) Log.error("BACKEND", "accept failed", ex);
            }
        }
    }

    private void handle(Socket socket) {
        try (socket; BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
             PrintWriter writer = new PrintWriter(new OutputStreamWriter(socket.getOutputStream()), true)) {
            socket.setSoTimeout(config.socketTimeoutMs());
            String request = reader.readLine();
            if (request == null || !request.startsWith("REQUEST|")) {
                writer.println("ERROR|invalid backend request");
                return;
            }
            Thread.sleep(config.backendDelayMs());
            long count = processed.incrementAndGet();
            String[] fields = request.split("\\|", 3);
            String path = fields.length > 1 ? fields[1] : "/";
            String client = fields.length > 2 ? fields[2] : "unknown";
            String body = "{\"service\":\"java-backend\",\"path\":\"" + safe(path) +
                    "\",\"client\":\"" + safe(client) + "\",\"processedRequests\":" + count + "}";
            writer.println("OK|" + body);
            Log.info("BACKEND", "processed " + path + " from " + client + " (#" + count + ")");
        } catch (IOException ex) { if (running) Log.error("BACKEND", "request failed", ex); }
        catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
    }

    private static String safe(String value) { return value.replace('"', '\'').replace('|', '_'); }
    public long processed() { return processed.get(); }
    @Override public void close() { running = false; try { if (serverSocket != null) serverSocket.close(); } catch (IOException ignored) { } workers.shutdownNow(); }
}