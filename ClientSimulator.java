package com.ratelimiter.client;

import com.ratelimiter.config.AppConfig;
import com.ratelimiter.util.Log;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

/** CLI load generator for normal, burst, and multi-client scenarios. */
public final class ClientSimulator {
    private ClientSimulator() { }

    public static void run(AppConfig config, String[] args) throws InterruptedException {
        int gatewayPort = AppConfig.intArg(args, "gateway", config.gatewayPort());
        int requests = AppConfig.intArg(args, "requests", 5);
        int interval = AppConfig.intArg(args, "interval", 250);
        int clients = AppConfig.intArg(args, "clients", 1);
        String clientPrefix = AppConfig.valueArg(args, "client", "student-client");
        ExecutorService pool = Executors.newFixedThreadPool(clients);
        List<Future<?>> jobs = new ArrayList<>();
        for (int client = 1; client <= clients; client++) {
            String key = clientPrefix + "-" + client;
            jobs.add(pool.submit(() -> send(config.host(), gatewayPort, requests, interval, key)));
        }
        for (Future<?> job : jobs) try { job.get(); } catch (ExecutionException ex) { Log.error("CLIENT", "simulation failed", (Exception) ex.getCause()); }
        pool.shutdown();
    }

    private static void send(String host, int port, int requests, int interval, String clientKey) {
        for (int i = 1; i <= requests; i++) {
            long started = System.currentTimeMillis();
            try (Socket socket = new Socket(host, port)) {
                socket.setSoTimeout(8000);
                PrintWriter writer = new PrintWriter(new OutputStreamWriter(socket.getOutputStream()), true);
                writer.println("GET /api/demo HTTP/1.1");
                writer.println("Host: " + host);
                writer.println("X-Client-Key: " + clientKey);
                writer.println("Connection: close"); writer.println();
                BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                String status = reader.readLine();
                String body = readBody(reader);
                Log.info("CLIENT", clientKey + " request=" + i + " status=" + (status == null ? "NO_RESPONSE" : status) +
                        " latency=" + (System.currentTimeMillis() - started) + "ms response=" + body);
            } catch (IOException ex) { Log.error("CLIENT", clientKey + " request=" + i + " failed", ex); }
            if (interval > 0 && i < requests) try { Thread.sleep(interval); } catch (InterruptedException ex) { Thread.currentThread().interrupt(); return; }
        }
    }

    private static String readBody(BufferedReader reader) throws IOException {
        StringBuilder body = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) body.append(line);
        String value = body.toString();
        return value.length() > 180 ? value.substring(0, 180) + "..." : value;
    }
}