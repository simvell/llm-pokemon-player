package com.simvel.pokemon;

import com.simvel.pokemon.domain.VisionResponse2;

import java.awt.Point;
import java.util.*;

public class WorldModel {

    // Each key is a world coordinate (Point), and the value is a Tile object.
    private final Map<Point, Tile> worldGrid;
    private String currentInstance = "init";
    private int offsetX = -5;
    private int offsetY = -5;
    private String facing = "down";

    public WorldModel() {
        this.worldGrid = new HashMap<>();
    }

    /**
     * A dedicated object representing a point in the world.
     * Contains a frequency map for full descriptions and additional properties.
     */
    public static class Tile {
        private final Map<String, Integer> descriptionCounts;
        private Boolean walkable;
        private Boolean interactable;
        private Boolean portal;

        public Tile() {
            this.descriptionCounts = new HashMap<>();
            this.walkable = null;
            this.interactable = null;
            this.portal = null;
        }

        public Map<String, Integer> getDescriptionCounts() {
            return descriptionCounts;
        }

        /**
         * Updates the frequency map with the provided description.
         *
         * @param description The full descriptive label.
         */
        public void updateDescription(String description) {
            descriptionCounts.put(description, descriptionCounts.getOrDefault(description, 0) + 1);
        }

        /**
         * Returns a string representation of the tile.
         * In this case, it returns the most frequent description (or "Unknown" if none exists).
         */
        @Override
        public String toString() {
            if (descriptionCounts.isEmpty()) {
                return "Unknown";
            }
            int max = Collections.max(descriptionCounts.values());
            List<String> candidates = new ArrayList<>();
            for (Map.Entry<String, Integer> entry : descriptionCounts.entrySet()) {
                if (entry.getValue() == max) {
                    candidates.add(entry.getKey());
                }
            }
            return candidates.get(new Random().nextInt(candidates.size()));
        }
    }

    /**
     * Updates the world model using a vision response.
     * The vision response grid is mapped into the world using the provided offset.
     * The full descriptive labels provided by the vision language model are stored.
     *
     * @param response The vision response containing a grid of full descriptive labels.
     */
    public void updateWorld(VisionResponse2 response, boolean sceneChange, String prevAction, boolean ported)
    {
        boolean moved = sceneChange && response.overworld();

        int currentTileX = offsetX + 4;
        int currentTileY = offsetY + 4;
        int facingTileX = currentTileX;
        int facingTileY = currentTileY;

        System.out.println("Now at " + currentTileX + " " + currentTileY);

        List<String> movement = List.of("up", "down", "left", "right");
        boolean attemptedMove = movement.contains(prevAction);
        if (attemptedMove)
        {
            this.facing = prevAction;
        }

        if (facing.equals("up"))
        {
            facingTileY--;
            if (moved)
            {
                offsetY--;
                facingTileY--;
            }
        }
        if (facing.equals("down"))
        {
            facingTileY++;
            if (moved)
            {
                offsetY++;
                facingTileY++;
            }
        }
        if (facing.equals("right"))
        {
            facingTileX++;
            if (moved)
            {
                offsetX++;
                facingTileX++;
            }
        }
        if (facing.equals("left"))
        {
            facingTileX--;
            if (moved)
            {
                offsetX--;
                facingTileX--;
            }
        }

        if (moved)
        {
            System.out.println("Moved " + facing + " now at " + currentTileX + " " + currentTileY);
        }
        System.out.println("Facing " + facingTileX + " " + facingTileY);

        List<List<String>> grid = response.grid();
        for (int row = 0; row < grid.size(); row++) {
            List<String> gridRow = grid.get(row);
            for (int col = 0; col < gridRow.size(); col++) {
                int worldX = offsetX + col;
                int worldY = offsetY + row;
                String label = gridRow.get(col);
                String description = response.keys().get(label);
                Point point = new Point(worldX, worldY);
                // Create a new Tile if one doesn't exist
                Tile tile = worldGrid.computeIfAbsent(point, k -> new Tile());
                tile.updateDescription(description);
            }
        }

        this.worldGrid.get(new Point(currentTileX, currentTileY)).walkable = true;

        boolean stuck = response.overworld() && !sceneChange && attemptedMove;
        System.out.println("Stuck " + stuck + " overworld " + response.overworld() + " scenechange " + sceneChange + " attemptedmove " + attemptedMove);
        if (stuck)
        {
            this.worldGrid.get(new Point(facingTileX, facingTileY)).walkable = false;
        }

        if (ported)
        {
            // change offsets and instance
            // Protocol to encode that
            this.worldGrid.get(new Point(currentTileX, currentTileY)).portal = true;
            this.currentInstance = currentInstance + currentTileX + "_" + currentTileY;
            System.out.println("Ported " + ported);
        }

        boolean interacted = !response.overworld() && prevAction.equalsIgnoreCase("A");
        if (interacted)
        {
            // tile in facing direction should be tagged as interactable
            this.worldGrid.get(new Point(facingTileX, facingTileY)).interactable = true;
            System.out.println("Interacted " + interacted);
        }
    }

    public String getMostFrequentDescriptionAt(int x, int y) {
        Map<String, Integer> aggregated = new HashMap<>();
        Random random = new Random();

        // Iterate over the 3x3 neighborhood centered at (x, y)
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                int nx = x + dx;
                int ny = y + dy;
                Point neighborPoint = new Point(nx, ny);
                Tile tile = worldGrid.get(neighborPoint);
                if (tile == null || tile.getDescriptionCounts().isEmpty()) continue;  // Ignore tiles with no data

                // Add counts directly, without weighting
                for (Map.Entry<String, Integer> entry : tile.getDescriptionCounts().entrySet()) {
                    aggregated.put(entry.getKey(), aggregated.getOrDefault(entry.getKey(), 0) + entry.getValue());
                }
            }
        }
        if (aggregated.isEmpty()) {
            return "Unknown";
        }
        int maxCount = aggregated.values().stream().max(Integer::compareTo).orElse(0);
        List<String> maxCandidates = aggregated.entrySet().stream()
            .filter(e -> e.getValue() == maxCount)
            .map(Map.Entry::getKey)
            .toList();
        return maxCandidates.get(random.nextInt(maxCandidates.size()));
    }

    public Surroundings<Double> querySurroundingsConfidence(int centerX, int centerY, int radius) {
        Map<Point, Double> result = new HashMap<>();

        for (int y = centerY - radius; y <= centerY + radius; y++) {
            for (int x = centerX - radius; x <= centerX + radius; x++) {
                Map<String, Integer> aggregated = new HashMap<>();
                int totalCount = 0;

                // Aggregate data from the 3x3 neighborhood of (x, y)
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        int nx = x + dx;
                        int ny = y + dy;
                        Point neighborPoint = new Point(nx, ny);
                        Tile tile = worldGrid.get(neighborPoint);
                        if (tile == null || tile.getDescriptionCounts().isEmpty()) continue;

                        // Add counts directly without weighting
                        for (Map.Entry<String, Integer> entry : tile.getDescriptionCounts().entrySet()) {
                            aggregated.put(entry.getKey(), aggregated.getOrDefault(entry.getKey(), 0) + entry.getValue());
                            totalCount += entry.getValue();
                        }
                    }
                }
                double confidence = 0.0;
                if (!aggregated.isEmpty() && totalCount > 0) {
                    int maxCount = aggregated.values().stream().max(Integer::compareTo).orElse(0);
                    confidence = (double) maxCount / totalCount;
                }
                result.put(new Point(x, y), confidence);
            }
        }
        return new Surroundings<>(centerX - radius, centerX + radius, centerY - radius, centerY + radius, result);
    }


    public Surroundings<String> querySurroundings(int radius) {

        Map<Point, String> result = new HashMap<>();
        for (int y = this.offsetY + 4 - radius; y <= this.offsetY + 4 + radius; y++) {
            for (int x = this.offsetX + 4 - radius; x <= this.offsetX + 4 + radius; x++) {
                result.put(new Point(x, y), getMostFrequentDescriptionAt(x, y));
            }
        }
        return new Surroundings<>(this.offsetX + 4 - radius, this.offsetX + 4 + radius, this.offsetY + 4 - radius, this.offsetY + 4 + radius, result);
    }

    public Surroundings<Boolean> querySurroundingsWalkable(int centerX, int centerY, int radius) {
        Map<Point, Boolean> result = new HashMap<>();
        for (int y = centerY - radius; y <= centerY + radius; y++) {
            for (int x = centerX - radius; x <= centerX + radius; x++) {
                Point point = new Point(x, y);
                Tile tile = worldGrid.get(point);
                result.put(point, tile.walkable);
            }
        }
        return new Surroundings<>(centerX - radius, centerX + radius, centerY - radius, centerY + radius, result);
    }


    public static class Surroundings<T> {
        private final int minX;
        private final int maxX;
        private final int minY;
        private final int maxY;
        private final Map<Point, T> grid;

        public Surroundings(int minX, int maxX, int minY, int maxY, Map<Point, T> grid) {
            this.minX = minX;
            this.maxX = maxX;
            this.minY = minY;
            this.maxY = maxY;
            this.grid = grid;
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder();
            for (int y = minY; y <= maxY; y++) {
                for (int x = minX; x <= maxX; x++) {
                    Point point = new Point(x, y);
                    T value = grid.get(point);
                    sb.append(value).append(" ");
                }
                sb.append("\n");
            }
            // If the grid holds Double values, compute and append the average confidence (excluding zeros)
            if (!grid.isEmpty() && grid.values().iterator().next() instanceof Double) {
                double sum = 0.0;
                int count = 0;
                for (T value : grid.values()) {
                    Double d = (Double) value;
                    if (d != 0.0) {
                        sum += d;
                        count++;
                    }
                }
                double average = count > 0 ? sum / count : 0.0;
                sb.append("Average Confidence (non-zero): ").append(String.format("%.2f", average)).append("\n");
            }
            return sb.toString();
        }
    }
}

