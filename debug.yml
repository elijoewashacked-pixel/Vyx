package com.apexac.integration;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Async Discord webhook sender with strict host allow-list and short payloads. */
public final class DiscordWebhookService {
    private final HttpClient client;
    private final Logger logger;
    private final Duration timeout;

    public DiscordWebhookService(Logger logger, int timeoutSeconds) {
        this.logger = logger;
        this.timeout = Duration.ofSeconds(Math.max(1, Math.min(15, timeoutSeconds)));
        this.client = HttpClient.newBuilder().connectTimeout(timeout).build();
    }

    public CompletableFuture<Boolean> send(String webhookUrl, String content) {
        return send(webhookUrl, null, content);
    }

    public CompletableFuture<Boolean> send(String webhookUrl, String username, String content) {
        if (!isAllowedWebhook(webhookUrl) || content == null || content.isBlank()) {
            return CompletableFuture.completedFuture(false);
        }
        StringBuilder payload = new StringBuilder(256);
        payload.append("{\"content\":\"")
                .append(escape(content.substring(0, Math.min(1900, content.length())))).append('\"');
        if (username != null && !username.isBlank()) {
            payload.append(",\"username\":\"")
                    .append(escape(username.substring(0, Math.min(80, username.length())))).append('\"');
        }
        // Evidence alerts must never create @everyone/@here/role pings.
        payload.append(",\"allowed_mentions\":{\"parse\":[]}}");
        String json = payload.toString();
        HttpRequest request = HttpRequest.newBuilder(URI.create(webhookUrl))
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        return client.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                .thenApply(response -> response.statusCode() >= 200 && response.statusCode() < 300)
                .exceptionally(ex -> {
                    logger.log(Level.FINE, "Discord webhook delivery failed.", ex);
                    return false;
                });
    }

    private static boolean isAllowedWebhook(String value) {
        if (value == null || value.length() > 500) return false;
        try {
            URI uri = URI.create(value);
            String host = uri.getHost();
            return "https".equalsIgnoreCase(uri.getScheme()) && host != null
                    && (host.equalsIgnoreCase("discord.com") || host.equalsIgnoreCase("discordapp.com"))
                    && uri.getPath() != null && uri.getPath().startsWith("/api/webhooks/");
        } catch (IllegalArgumentException ex) { return false; }
    }

    private static String escape(String value) {
        StringBuilder out = new StringBuilder(value.length() + 16);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\' -> out.append("\\\\");
                case '"' -> out.append("\\\"");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> { if (c >= 0x20) out.append(c); }
            }
        }
        return out.toString();
    }
}
