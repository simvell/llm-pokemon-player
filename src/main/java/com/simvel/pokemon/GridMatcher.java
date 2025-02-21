package com.simvel.pokemon;

import java.awt.Point;
import java.util.List;
import java.util.Map;

public class GridMatcher {

    /**
     * Finds the point in the canonical grid that best aligns the observed grid.
     * If the best alignment has less than half label agreement, returns null.
     *
     * @param canonicalGrid A map representing the canonical grid (sparse, with Point keys).
     * @param observedGrid  A 10x9 grid (List of Lists) representing the observed labels.
     * @return The Point in the canonical grid where the center of the observed grid best fits,
     *         or null if the best fit has less than half agreement.
     */
    public static Point findObservedCenter(Map<Point, String> canonicalGrid, List<List<String>> observedGrid) {
        // Validate observed grid dimensions.
        if (observedGrid == null || observedGrid.isEmpty() || observedGrid.getFirst().isEmpty()) {
            return null;
        }
        
        int observedRows = observedGrid.size();        // Should be 10.
        int observedCols = observedGrid.getFirst().size();     // Should be 9.

        // Define the "center" of the observed grid.
        // (Here, using integer division: for 10 rows and 9 cols, center = (10/2, 9/2) = (5, 4)).
        int centerRow = observedRows / 2;
        int centerCol = observedCols / 2;

        // Total number of cells in the observed grid (assuming all are non-null labels).
        int totalCells = observedRows * observedCols;
        // We require at least half the labels to agree.
        int threshold = totalCells / 2;

        Point bestCandidate = null;
        int bestMatchCount = 0;

        // Try each point in the canonical grid as a potential candidate for the observed grid's center.
        for (Point candidateCenter : canonicalGrid.keySet()) {
            int matchCount = 0;
            
            // For each cell in the observed grid, calculate where it would fall on the canonical grid.
            for (int i = 0; i < observedRows; i++) {
                for (int j = 0; j < observedCols; j++) {
                    String observedLabel = observedGrid.get(i).get(j);
                    
                    // Compute the corresponding canonical grid point.
                    // Note: In our representation, the column index corresponds to x and the row index to y.
                    int canonicalX = candidateCenter.x + (j - centerCol);
                    int canonicalY = candidateCenter.y + (i - centerRow);
                    Point canonicalPoint = new Point(canonicalX, canonicalY);
                    
                    String canonicalLabel = canonicalGrid.get(canonicalPoint);
                    
                    // Count as a match if both labels exist and are equal.
                    if (observedLabel != null && canonicalLabel != null && observedLabel.equals(canonicalLabel)) {
                        matchCount++;
                    }
                }
            }
            
            // Update best candidate if this candidate has a higher match count.
            if (matchCount > bestMatchCount) {
                bestMatchCount = matchCount;
                bestCandidate = candidateCenter;
            }
        }

        // If the best match does not meet the threshold, return null.
        if (bestMatchCount < threshold) {
            return null;
        }
        return bestCandidate;
    }
    
    // Example usage (for demonstration purposes)
    public static void main(String[] args) {
        // You would build your canonicalGrid (Map<Point, String>) and observedGrid (List<List<String>>)
        // then call:
        // Point center = findObservedCenter(canonicalGrid, observedGrid);
        // System.out.println("Center found at: " + center);
    }
}
