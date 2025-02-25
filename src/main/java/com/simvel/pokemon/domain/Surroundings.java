package com.simvel.pokemon.domain;

import java.awt.*;
import java.util.Map;

public class Surroundings<T> {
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