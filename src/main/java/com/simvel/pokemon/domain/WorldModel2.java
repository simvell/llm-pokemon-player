package com.simvel.pokemon.domain;

import com.simvel.pokemon.GridMatcher;
import com.simvel.pokemon.ImageSimilarity;
import org.jetbrains.annotations.NotNull;

import java.awt.*;
import java.util.List;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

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
        this.tiles = new ConcurrentHashMap<>();
        this.worldGrid = new HashMap<>();
    }

    public Map<String, Tile> getTiles()
    {
        return tiles;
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
            this.id = UUID.randomUUID().toString().split("-")[0];;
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

        public String getBase64Representation()
        {
            return base64Representation;
        }

        public String getId()
        {
            return id;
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

    public void updateWorld(String prevAction, VisionResponse2 response, List<Tile> observedTiles)
    {
        Point observedCenter = GridMatcher.findObservedCenter(this.worldGrid, tokenIdGrid(observedTiles));

        Point moveVector;
        boolean newArea = observedCenter == null;
        if (newArea)
        {
            observedCenter = new Point(0, 0);
            // Invent new area
        }
        moveVector = new Point(observedCenter.x - currentPosition.x, observedCenter.y - currentPosition.y);

        this.currentPosition = observedCenter;

        if (moveVector.getX() != 0 && moveVector.getY() != 0)
        {
            System.out.println("Moved " + moveVector + " now at " + observedCenter);
        }
        System.out.println("Now at " + observedCenter);

        List<List<Tile>> observedGrid = tokenGrid(observedTiles);

        // Go through each tile in observed grid and update descriptions
        for (int i = 0; i < 9; i++) {
            List<Tile> gridRow = observedGrid.get(i);
            for (int j = 0; j < 10; j++) {
                Tile tile = gridRow.get(j);
                String description = response.keys().get(tile.getId());
                if (!tiles.containsKey(tile.getId()))
                {
                    tiles.put(tile.getId(), tile);
                }
                // TODO might be an idea to use compute here to use bieffects if something has changed
                this.worldGrid.put(new Point(j - 4, i - 4), tile.getId());
                tile.updateDescription(description);
            }
        }

        System.out.println("");
        // Is there a difference between world grid and current view? Since we
        /*List<List<String>> currentViewDescriptions = new ArrayList<>();
        for (int i = 0; i < 9; i++)
        {
            currentViewDescriptions.add(new ArrayList<>());
            for (int j = 0; j < 10; j++)
            {
                String id = observedGrid.get(i).get(j).getId();
                boolean exists = tiles.containsKey(id);
                if (!exists)
                {
                    String finalId = id;
                    id = tiles.values().stream()
                        .filter(tile -> tile.base64Representation.equals(finalId))
                        .findFirst().get().id;
                }
                Tile tile = this.tiles.get(id);
                currentViewDescriptions.getLast().add(tile.getMostCommonDescription());
            }
        }

        return currentViewDescriptions;*/
    }

    @NotNull
    public static List<List<String>> tokenIdGrid(List<Tile> observedTiles)
    {
        List<List<String>> observedGrid = new ArrayList<>();
        int row;
        for (int i = 0; i < 90; i++)
        {
            if (i < 9)
            {
                observedGrid.add(new ArrayList<>());
            }
            row = i % 9;
            observedGrid.get(row).add(observedTiles.get(i).getId());
        }
        return observedGrid;
    }

    @NotNull
    public static List<List<Tile>> tokenGrid(List<Tile> observedTiles)
    {
        List<List<Tile>> observedGrid = new ArrayList<>();
        int row;
        for (int i = 0; i < 90; i++)
        {
            if (i < 9)
            {
                observedGrid.add(new ArrayList<>());
            }
            row = i % 9;
            observedGrid.get(row).add(observedTiles.get(i));
        }
        return observedGrid;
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

    public Surroundings<Tile> querySurroundingTiles(int radius) {

        Map<Point, Tile> result = new HashMap<>();
        for (int x = this.currentPosition.x - radius; x <= this.currentPosition.x + radius; x++) {
            for (int y = this.currentPosition.y - radius; y <= this.currentPosition.y + radius; y++) {
                String o = this.worldGrid.get(new Point(x, y));
                Tile tile = this.tiles.get(o);
                result.put(new Point(x, y), tile);
            }
        }
        return new Surroundings<>(this.currentPosition.x - radius, this.currentPosition.x + radius, this.currentPosition.y - radius, this.currentPosition.y + radius, result);
    }

    public Surroundings<String> querySurroundings(int radius) {

        Map<Point, String> result = new HashMap<>();
        for (int x = this.currentPosition.x - radius; x <= this.currentPosition.x + radius; x++) {
            for (int y = this.currentPosition.y - radius; y <= this.currentPosition.y + radius; y++) {
                String o = this.worldGrid.get(new Point(x, y));
                Tile tile = this.tiles.get(o);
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
            if (!grid.isEmpty() && grid.values().iterator().next() instanceof Tile)
            {
                for (int y = minY; y <= maxY; y++) {
                    for (int x = minX; x <= maxX; x++) {
                        Point point = new Point(x, y);
                        Tile value = (Tile) grid.get(point);
                        sb.append(value.getMostCommonDescription()).append(" | ");
                    }
                    sb.append("\n------------------------------\n");
                }
            }
            else
            {
                for (int y = minY; y <= maxY; y++) {
                    for (int x = minX; x <= maxX; x++) {
                        Point point = new Point(x, y);
                        T value = grid.get(point);
                        sb.append(value).append(" ");
                    }
                    sb.append("\n");
                }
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

