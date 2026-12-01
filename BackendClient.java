package com.ratelimiter.gateway;

import com.ratelimiter.config.AppConfig;

import java.io.*;
import java.net.Socket;

public final class BackendClient {
    private final AppConfig config;
    public BackendClient(AppConfig config) { this.config = config; }

    public String forward(String path, String clientKey) throws IOException {
        try (Socket socket = new Socket(config.host(), config.backendPort())) {
            socket.setSoTimeout(config.socketTimeoutMs());
            PrintWriter writer = new PrintWriter(new OutputStreamWriter(socket.getOutputStream()), true);
            writer.println("REQUEST|" + path.replace('|', '_') + "|" + clientKey.replace('|', '_'));
            String response = new BufferedReader(new InputStreamReader(socket.getInputStream())).readLine();
            if (response == null || !response.startsWith("OK|")) throw new IOException(response == null ? "backend closed connection" : response);
            return response.substring(3);
        }
    }
}