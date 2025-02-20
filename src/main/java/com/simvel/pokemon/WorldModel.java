package com.simvel.pokemon;

import java.awt.Point;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;

public class WorldModel {

    // Each key is a world coordinate (Point), and the value is a frequency map for full descriptions.
    private final Map<Point, Map<String, Integer>> worldGrid;

    public WorldModel() {
        this.worldGrid = new HashMap<>();
    }

    /**
     * Updates the world model using a vision response.
     * The vision response grid is mapped into the world using the provided offset.
     * The full descriptive labels provided by the vision language model are stored.
     *
     * @param offsetX  The x-coordinate offset (top-left of the grid in world coordinates).
     * @param offsetY  The y-coordinate offset (top-left of the grid in world coordinates).
     * @param response The vision response containing a grid of full descriptive labels.
     */
    public void updateWorld(int offsetX, int offsetY, VisionSuperposition.VisionResponse response) {
        List<List<String>> grid = response.grid();
        for (int row = 0; row < grid.size(); row++) {
            List<String> gridRow = grid.get(row);
            for (int col = 0; col < gridRow.size(); col++) {
                int worldX = offsetX + col;
                int worldY = offsetY + row;
                String label = gridRow.get(col);
                String description = response.keys().get(label);
                Point point = new Point(worldX, worldY);
                worldGrid.computeIfAbsent(point, k -> new HashMap<>());
                Map<String, Integer> counts = worldGrid.get(point);
                counts.put(description, counts.getOrDefault(description, 0) + 1);
            }
        }
    }

    /**
     * Retrieves the most frequently observed full description at a given world coordinate.
     * In case of ties, one is chosen at random.
     *
     * @param x The x-coordinate.
     * @param y The y-coordinate.
     * @return The full description with the highest count, or "Unknown" if no data exists.
     */
    public String getMostFrequentDescriptionAt(int x, int y) {
        Point point = new Point(x, y);
        Map<String, Integer> counts = worldGrid.get(point);
        if (counts == null || counts.isEmpty()) {
            return "Unknown";
        }
        int maxCount = counts.values().stream().max(Integer::compareTo).orElse(0);
        List<String> maxCandidates = counts.entrySet().stream()
            .filter(entry -> entry.getValue() == maxCount)
            .map(Map.Entry::getKey)
            .collect(Collectors.toList());
        Random random = new Random();
        return maxCandidates.get(random.nextInt(maxCandidates.size()));
    }

    /**
     * Queries the world model for the confidence of the most frequently observed description in a square region.
     * For each coordinate, the confidence is calculated as:
     *   confidence = (count of majority description) / (total counts at that coordinate)
     * If there is no data, the confidence is 0.0.
     *
     * @param centerX The x-coordinate of the center.
     * @param centerY The y-coordinate of the center.
     * @param radius  The radius (in number of tiles) around the center to include.
     * @return A Surroundings object wrapping the grid of confidence values.
     */
    public Surroundings<Double> querySurroundingsConfidence(int centerX, int centerY, int radius) {
        Map<Point, Double> result = new HashMap<>();
        for (int y = centerY - radius; y <= centerY + radius; y++) {
            for (int x = centerX - radius; x <= centerX + radius; x++) {
                Point point = new Point(x, y);
                Map<String, Integer> counts = worldGrid.get(point);
                double confidence;
                if (counts == null || counts.isEmpty()) {
                    confidence = 0.0;
                } else {
                    int totalCount = counts.values().stream().mapToInt(Integer::intValue).sum();
                    int maxCount = counts.values().stream().max(Integer::compareTo).orElse(0);
                    confidence = (double) maxCount / totalCount;
                }
                result.put(point, confidence);
            }
        }
        return new Surroundings<>(centerX - radius, centerX + radius, centerY - radius, centerY + radius, result);
    }

    /**
     * Queries the world model for the most frequently observed full descriptions in a square region.
     * The region is defined by a center coordinate and a radius.
     *
     * @param centerX The x-coordinate of the center.
     * @param centerY The y-coordinate of the center.
     * @param radius  The radius (in number of tiles) around the center to include.
     * @return A Surroundings object wrapping the grid of most frequently observed descriptions.
     */
    public Surroundings<String> querySurroundings(int centerX, int centerY, int radius) {
        Map<Point, String> result = new HashMap<>();
        for (int y = centerY - radius; y <= centerY + radius; y++) {
            for (int x = centerX - radius; x <= centerX + radius; x++) {
                result.put(new Point(x, y), getMostFrequentDescriptionAt(x, y));
            }
        }
        return new Surroundings<>(centerX - radius, centerX + radius, centerY - radius, centerY + radius, result);
    }

    /**
     * A generic class to wrap the query results and provide a formatted grid output.
     *
     * @param <T> The type of value stored at each grid cell.
     */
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
