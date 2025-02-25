package com.simvel.pokemon.domain;

import com.simvel.pokemon.GridMatcher;
import org.jetbrains.annotations.NotNull;

import java.awt.*;
import java.util.List;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class WorldModel2
{
    private final Map<String, Tile> tiles;
    private RoomNode currentPosition = null;

    public WorldModel2() {
        this.tiles = new ConcurrentHashMap<>();
    }

    public Map<String, Tile> getTiles()
    {
        return tiles;
    }

    public void updateWorld(String prevAction, VisionResponse2 response, List<Tile> observedTiles)
    {
        // Find observedTiles' offset/overlap from nodes and determine the current one. If none are sufficiently close, make the current observedTiles a new node and create
        // What should it take to add a loop? We can manage without loops and just have a tree. But, in that case we should have a mechanism to allow branch hopping
        // False positives are worse than false negatives.

        //
        List<List<String>> observedGrid1 = tokenIdGrid(observedTiles);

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
                // Positive x is right, positive y is down
                //this.worldGrid.put(new Point(j - 4 + observedCenter.y, i - 4 + observedCenter.x), tile.getId());
                tile.updateDescription(description);
            }
        }

        System.out.println("Done with model update");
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
}

