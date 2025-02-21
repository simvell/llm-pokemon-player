package com.simvel.pokemon.domain;

import com.simvel.pokemon.GridMatcher;
import com.simvel.pokemon.ImageSimilarity;

import java.awt.*;
import java.util.List;
import java.util.*;

public class WorldModel2
{
    // ids at points
    private final Map<Point, String> worldGrid;
    // tiles with ids
    private final Map<String, Tile> tiles;
    private String currentInstance = "init";
    private Point currentPosition = new Point(0, 0);
    private String facing = "down";

    public WorldModel2() {
        this.tiles = new HashMap<>();
        this.worldGrid = new HashMap<>();
    }

    public String findAssociatedTile(String base64Img)
    {
        return this.tiles.entrySet().stream()
            .map(entry -> new AbstractMap.SimpleEntry<>(
                entry,
                ImageSimilarity.similarityBase64(base64Img, entry.getValue().base64Representation)
            ))
            .filter(e -> e.getValue() != null && e.getValue() >= 0.95)
            .max(Comparator.comparingDouble(Map.Entry::getValue))
            .map(Map.Entry::getKey)
            .map(Map.Entry::getKey)
            .orElse(base64Img);

    }

    public static class Tile {
        private final String id;
        private final String base64Representation;
        private final Map<String, Integer> descriptionCounts;
        private Boolean walkable;
        private Boolean statik;
        private Boolean interactable;
        private Boolean portal;

        public Tile(String base64Representation) {
            this.id = UUID.randomUUID().toString();;
            this.base64Representation = base64Representation;
            this.descriptionCounts = new HashMap<>();
            this.walkable = null;
            this.statik = null;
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
            return getMostCommonDescription();
        }

        private String getMostCommonDescription()
        {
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
     * @param response     The vision response containing a grid of full descriptive labels.
     * @param observedGrid
     */
    public List<List<String>> updateWorld(String prevAction, VisionResponse2 response, List<List<String>> observedGrid)
    {
        List<List<String>> suggestedGrid = response.grid();

        Point observedCenter = GridMatcher.findObservedCenter(this.worldGrid, observedGrid);

        Point moveVector;
        boolean newArea = observedCenter == null;
        if (newArea)
        {
            observedCenter = new Point(0, 0);
            moveVector = new Point(0, 0);
            // Invent new area
        }
        moveVector = new Point(observedCenter.x - currentPosition.x, observedCenter.y - currentPosition.y);

        List<String> movement = List.of("up", "down", "left", "right");
        boolean attemptedMove = movement.contains(prevAction);

        this.currentPosition.move(moveVector.x, moveVector.y);

        if (moveVector.getX() != 0 && moveVector.getY() != 0)
        {
            System.out.println("Moved " + moveVector + " now at " + observedCenter);
        }
        System.out.println("Now at " + observedCenter);

        // Go through each tile in observed grid and add to tiles/worldGrid if needed. Then update descriptions
        for (int row = 0; row < 9; row++) {
            List<String> gridRow = observedGrid.get(row);
            for (int col = 0; col < 10; col++) {
                String idOrBase64img = gridRow.get(col);
                Point point = new Point(col - 4 + currentPosition.x, row - 4 + currentPosition.y);

                boolean isImage = idOrBase64img.length() > 100;
                if (isImage)
                {
                    String finalIdOrBase64img = idOrBase64img;
                    Optional<Tile> tile = tiles.values().stream()
                        .filter(t -> t.base64Representation.equals(finalIdOrBase64img))
                        .findFirst();

                    if (tile.isEmpty())
                    {
                        // New image, add to tiles
                        Tile newTile = new Tile(idOrBase64img);
                        tiles.put(newTile.id, newTile);
                        idOrBase64img = newTile.id;
                    }
                    else
                    {
                        // New image but was added this iteration
                        idOrBase64img = tile.get().id;
                    }
                }
                worldGrid.putIfAbsent(point, idOrBase64img);
                String description = response.keys().get(suggestedGrid.get(row).get(col));
                Tile tile = tiles.get(idOrBase64img);
                tile.updateDescription(description);
            }
        }

        List<List<String>> currentView = new ArrayList<>();
        for (int i = 0; i < 9; i++)
        {
            currentView.add(new ArrayList<>());
            for (int j = 0; j < 10; j++)
            {
                String id = observedGrid.get(i).get(j);
                boolean exists = tiles.containsKey(id);
                if (!exists)
                {
                    String finalId = id;
                    id = tiles.values().stream()
                        .filter(tile -> tile.base64Representation.equals(finalId))
                        .findFirst().get().id;
                }
                Tile tile = this.tiles.get(id);
                currentView.getLast().add(tile.getMostCommonDescription());
            }
        }
        return currentView;
    }

    public Surroundings<Double> querySurroundingsConfidence(int radius) {
        Map<Point, Double> result = new HashMap<>();

        for (int y = this.currentPosition.y - radius; y <= this.currentPosition.y + radius; y++) {
            for (int x = this.currentPosition.x - radius; x <= this.currentPosition.x + radius; x++) {
                Map<String, Integer> aggregated = new HashMap<>();
                int totalCount = 0;

                // Aggregate data from the 3x3 neighborhood of (x, y)
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        int nx = x + dx;
                        int ny = y + dy;
                        Point neighborPoint = new Point(nx, ny);
                        String label = worldGrid.get(neighborPoint);
                        Tile tile = tiles.get(label);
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
        return new Surroundings<>(this.currentPosition.x - radius, this.currentPosition.x + radius, this.currentPosition.y - radius, this.currentPosition.y + radius, result);
    }


    public Surroundings<String> querySurroundings(int radius) {

        Map<Point, String> result = new HashMap<>();
        for (int y = this.currentPosition.y - radius; y <= this.currentPosition.y + radius; y++) {
            for (int x = this.currentPosition.x - radius; x <= this.currentPosition.x + radius; x++) {
                Tile tile = this.tiles.get(this.worldGrid.get(new Point(x, y)));
                result.put(new Point(x, y), tile.getMostCommonDescription());
            }
        }
        return new Surroundings<>(this.currentPosition.x - radius, this.currentPosition.x + radius, this.currentPosition.y - radius, this.currentPosition.y + radius, result);
    }

    public Surroundings<Boolean> querySurroundingsWalkable(int radius) {
        Map<Point, Boolean> result = new HashMap<>();
        for (int y = this.currentPosition.y - radius; y <= this.currentPosition.y + radius; y++) {
            for (int x = this.currentPosition.x - radius; x <= this.currentPosition.x + radius; x++) {
                Point point = new Point(x, y);
                String label = worldGrid.get(point);
                Tile tile = tiles.get(label);
                result.put(point, tile.walkable);
            }
        }
        return new Surroundings<>(this.currentPosition.x - radius, this.currentPosition.x + radius, this.currentPosition.y - radius, this.currentPosition.y + radius, result);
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

