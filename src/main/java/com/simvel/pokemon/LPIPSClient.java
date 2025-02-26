package com.simvel.pokemon;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.util.concurrent.Futures;
import com.simvel.pokemon.domain.Tile2;
import org.jetbrains.annotations.NotNull;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

public class LPIPSClient {
    private static final int MAX_RETRIES = 3;
    private static final Semaphore semaphore = new Semaphore(20);
    private static final ExecutorService executor = Executors.newFixedThreadPool(2);
    private static final HttpClient client = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .build();

    // uvicorn embed5:app --workers 12 --host 0.0.0.0 --port 8000

    public static List<Tile2> sendRequests(List<String> observedImages, Map<Integer, Tile2> establishedTiles, Map<Integer, Integer> tileCache)
    {
        try {
            List<ComparisonTask> tasks = getComparisonTasks(observedImages, establishedTiles, tileCache);

            // Wait until all comparisons have completed.
            CompletableFuture.allOf(tasks.stream()
                .map(task -> task.future)
                .toArray(CompletableFuture[]::new)).join();

            // Map each observed image to its best matching established tile (if any)
            Map<String, MatchResult> observedMatches = new HashMap<>();
            for (ComparisonTask task : tasks) {
                double distance;
                if (task.knownMatch)
                {
                    distance = 0.0;
                }
                else
                {
                    HttpResponse<String> response = task.future.get();
                    LpipsResponse lpipsRes = new ObjectMapper().readValue(response.body(), LpipsResponse.class);
                    distance = lpipsRes.lpips_distance;
                }
                // If the distance is below the threshold, consider it a match.
                if (distance < 0.2) {
                    // For multiple matches, keep the one with the smallest distance.
                    if (!observedMatches.containsKey(task.observedImage) || distance < observedMatches.get(task.observedImage).distance) {
                        observedMatches.put(task.observedImage, new MatchResult(task.establishedTile, distance));
                    }
                }
            }

            // Determine which observed images did not match any established tile.
            Set<String> unmatchedObserved = new HashSet<>(observedImages);
            unmatchedObserved.removeAll(observedMatches.keySet());

            // For each unmatched observed image, create a new tile candidate.
            // We store these in a map that associates each candidate with all observed images that produced it.
            Map<Tile2, Set<String>> newTileCandidates = new HashMap<>();
            for (String obsImage : unmatchedObserved) {
                // Assume the constructor builds a new tile from the observed image.
                Tile2 newTile = new Tile2(obsImage);
                Set<String> assigned = new HashSet<>();
                assigned.add(obsImage);
                newTileCandidates.put(newTile, assigned);
            }

            // Cross-compare candidate new tiles with each other and merge duplicates.
            List<Tile2> candidateTiles = new ArrayList<>(newTileCandidates.keySet());
            for (int i = 0; i < candidateTiles.size(); i++) {
                Tile2 tileA = candidateTiles.get(i);
                if (!newTileCandidates.containsKey(tileA)) continue; // already merged
                for (int j = i + 1; j < candidateTiles.size(); j++) {
                    Tile2 tileB = candidateTiles.get(j);
                    if (!newTileCandidates.containsKey(tileB)) continue;
                    double dist = computeLpipsDistance(tileA, tileB);
                    if (dist < 0.2) {
                        // 404766978
                        // Merge: add all observed images from tileB into tileA's set.
                        newTileCandidates.get(tileA).addAll(newTileCandidates.get(tileB));
                        // Remove tileB from the candidate set.
                        newTileCandidates.remove(tileB);
                    }
                }
            }

            // Update the mapping for all observed images that ended up as new tiles.
            for (Map.Entry<Tile2, Set<String>> newTileCandidate : newTileCandidates.entrySet()) {
                Tile2 canonicalTile = newTileCandidate.getKey();
                establishedTiles.put(canonicalTile.getCanonicalImage().hashCode(), canonicalTile);
                for (String obsImage : newTileCandidate.getValue()) {
                    observedMatches.put(obsImage, new MatchResult(canonicalTile, 0.0));
                }
            }

            // For every observed image that was processed, map its hashCode to the hashCode
            // of the canonical image of the Tile2 it is associated with.
            for (String obsImage : observedImages) {
                MatchResult match = observedMatches.get(obsImage);
                if (match != null) {
                    tileCache.put(obsImage.hashCode(), match.tile.getCanonicalImage().hashCode());
                }
            }
            // ---------------------------------------------

            // Prepare the final list mapping observed images in their original order to their resulting tile.
            List<Tile2> finalMappingList = new ArrayList<>();
            for (String obsImage : observedImages) {
                MatchResult match = observedMatches.get(obsImage);
                if (match != null) {
                    // Problem is that X is mapped to 404766978
                    finalMappingList.add(match.tile);
                } else {
                    // Fallback in case no mapping exists (this case shouldn't occur based on the logic).
                    finalMappingList.add(null);
                }
            }

            return finalMappingList;
        } catch (Exception e) {
            e.printStackTrace();
            return Collections.emptyList();
        }
    }

    @NotNull
    private static List<ComparisonTask> getComparisonTasks(List<String> observedImages, Map<Integer, Tile2> establishedTiles, Map<Integer, Integer> tileCache) throws InterruptedException
    {
        List<ComparisonTask> tasks = new ArrayList<>();

        // For each observed image, compare it with each already established tile.
        for (String obsImage : observedImages)
        {
            if (tileCache.containsKey(obsImage.hashCode()))
            {
                Tile2 tile2 = establishedTiles.get(tileCache.get(obsImage.hashCode()));
                tasks.add(new ComparisonTask(obsImage, tile2, true));
            } else
            {
                for (Tile2 estTile : establishedTiles.values())
                {
                    double ratio = Math.abs(((double) (obsImage.length() - estTile.getCanonicalImage().length()) / obsImage.length()));
                    if (ratio > 1.4)
                    {
                        // PNG complexity too different, probably not similar
                        continue;
                    }
                    String jsonPayload = String.format(
                        "{\"image1\": \"%s\", \"image2\": \"%s\"}",
                        obsImage, estTile.getCanonicalImage()
                    );

                    HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create("http://localhost:8000/lpips"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(jsonPayload))
                        .build();

                    semaphore.acquire();

                    CompletableFuture<HttpResponse<String>> future = sendWithRetry(client, request, 0, executor)
                        .whenComplete((resp, ex) -> semaphore.release());

                    // Save the task along with its input context.
                    ComparisonTask e = new ComparisonTask(obsImage, estTile, future);
                    tasks.add(e);
                }
            }
        }
        return tasks;
    }

    // Helper class to capture the context of a comparison.
    private static class ComparisonTask {
        String observedImage;
        Tile2 establishedTile;
        CompletableFuture<HttpResponse<String>> future;
        boolean knownMatch;

        public ComparisonTask(String observedImage, Tile2 establishedTile, CompletableFuture<HttpResponse<String>> future) {
            this.observedImage = observedImage;
            this.establishedTile = establishedTile;
            this.future = future;
            this.knownMatch = false;
        }

        public ComparisonTask(String observedImage, Tile2 establishedTile, boolean knownMatch) {
            this.observedImage = observedImage;
            this.establishedTile = establishedTile;
            this.future = CompletableFuture.completedFuture(null);
            this.knownMatch = knownMatch;
        }
    }

    // Helper class to record the best match for an observed image.
    private static class MatchResult {
        Tile2 tile;
        double distance;

        public MatchResult(Tile2 tile, double distance) {
            this.tile = tile;
            this.distance = distance;
        }
    }

    // Synchronous helper to compute LPIPS distance between two tiles.
    // This uses the same lpips service, but in a blocking call.
    private static double computeLpipsDistance(Tile2 tile1, Tile2 tile2) {
        try {
            String jsonPayload = String.format(
                "{\"image1\": \"%s\", \"image2\": \"%s\"}",
                tile1.getCanonicalImage(), tile2.getCanonicalImage()
            );
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:8000/lpips"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonPayload))
                .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            LpipsResponse res = new ObjectMapper().readValue(response.body(), LpipsResponse.class);
            return res.lpips_distance;
        } catch (Exception e) {
            e.printStackTrace();
            return Double.MAX_VALUE;
        }
    }

    private record LpipsResponse(double lpips_distance, String detail)
    {
    }

    // Recursive method to send a request with retry logic
    private static CompletableFuture<HttpResponse<String>> sendWithRetry(HttpClient client,
                                                                         HttpRequest request,
                                                                         int attempt,
                                                                         ExecutorService executor) {
        return client.sendAsync(request, HttpResponse.BodyHandlers.ofString())
            .exceptionallyComposeAsync(ex -> {
                System.err.println("Request failed on attempt " + (attempt + 1) + ": " + ex.getMessage());
                if (attempt < MAX_RETRIES) {
                    try {
                        // Backoff delay before retrying
                        Thread.sleep(200);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                    }
                    return sendWithRetry(client, request, attempt + 1, executor);
                } else {
                    CompletableFuture<HttpResponse<String>> failed = new CompletableFuture<>();
                    failed.completeExceptionally(ex);
                    return failed;
                }
            }, executor);
    }
}
