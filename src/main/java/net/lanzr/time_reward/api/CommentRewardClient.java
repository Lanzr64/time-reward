package net.lanzr.time_reward.api;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

public final class CommentRewardClient {
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(2))
            .build();
    private static final List<String> FALLBACK_HOSTS = List.of(
            "host.docker.internal", "172.17.0.1", "localhost", "127.0.0.1");

    private CommentRewardClient() {
    }

    public static CompletableFuture<Integer> fetchLevel(UUID playerId) {
        String token = System.getenv("MCBE_SERVER_TOKEN");
        if (token == null || token.isBlank()) {
            return CompletableFuture.failedFuture(new IllegalStateException("MCBE_SERVER_TOKEN is missing"));
        }
        try {
            return request(backendUrls().iterator(), "/comment-rewards/bridge/" + playerId, token.strip()).thenApply(response -> {
                if (response.statusCode() == 404) {
                    return 0;
                }
                if (response.statusCode() != 200) {
                    throw new IllegalStateException("Comment reward API returned HTTP " + response.statusCode());
                }
                return JsonParser.parseString(response.body()).getAsJsonObject().get("level").getAsInt();
            });
        } catch (IllegalArgumentException invalidConfiguration) {
            return CompletableFuture.failedFuture(new IllegalStateException("Invalid comment reward API configuration"));
        }
    }

    public static CompletableFuture<Boolean> fetchHonorBinding(UUID playerId) {
        String token = System.getenv("MCBE_SERVER_TOKEN");
        if (token == null || token.isBlank()) {
            return CompletableFuture.failedFuture(new IllegalStateException("MCBE_SERVER_TOKEN is missing"));
        }
        try {
            return request(backendUrls().iterator(), "/minecraft-binding/bridge/" + playerId, token.strip()).thenApply(response -> {
                if (response.statusCode() == 404) return false;
                if (response.statusCode() != 200) {
                    throw new IllegalStateException("Minecraft binding API returned HTTP " + response.statusCode());
                }
                return JsonParser.parseString(response.body()).getAsJsonObject().get("bound").getAsBoolean();
            });
        } catch (IllegalArgumentException invalidConfiguration) {
            return CompletableFuture.failedFuture(new IllegalStateException("Invalid Minecraft binding API configuration"));
        }
    }

    private static List<String> backendUrls() {
        String override = System.getenv().getOrDefault("TIME_REWARD_WEB_URL", "").strip();
        if (!override.isEmpty()) {
            return List.of(override.replaceFirst("/+$", ""));
        }
        String host = System.getProperty("backend.host", System.getenv().getOrDefault("BACKEND_HOST", "")).strip();
        var hosts = new LinkedHashSet<String>();
        if (!host.isEmpty()) {
            hosts.add(host);
        }
        hosts.addAll(FALLBACK_HOSTS);
        return hosts.stream().map(candidate -> "http://" + candidate + ":8080").toList();
    }

    private static CompletableFuture<HttpResponse<String>> request(
            Iterator<String> backends, String path, String token) {
        URI uri = URI.create(backends.next() + path);
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(4))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();
        return CLIENT.sendAsync(request, HttpResponse.BodyHandlers.ofString()).exceptionallyCompose(error -> {
            Throwable cause = error instanceof CompletionException ? error.getCause() : error;
            if (cause instanceof IOException && backends.hasNext()) {
                return request(backends, path, token);
            }
            return CompletableFuture.failedFuture(error);
        });
    }
}
