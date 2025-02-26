package com.simvel.pokemon.domain;

import java.util.*;

public class Tile2
{
        private final String id;
        private final String canonicalImage;
        private final LinkedList<String> recentDescriptions;
        public Tile2(String base64Representation) {
            this.id = UUID.randomUUID().toString().split("-")[1];
            this.canonicalImage = base64Representation;
            this.recentDescriptions = new LinkedList<>();
        }

    public String getId()
    {
        return id;
    }

    public String getCanonicalImage()
    {
        return canonicalImage;
    }

    public void updateRecentDescriptions(String description)
    {
        if (recentDescriptions.size() > 20)
        {
            recentDescriptions.removeFirst();
        }
        recentDescriptions.addLast(description);
    }

    public String getBestDescription()
    {
        if (recentDescriptions == null || recentDescriptions.isEmpty()) return null;

        String mostCommon = null;
        int maxCount = 0;

        for (String item : recentDescriptions) {
            int count = Collections.frequency(recentDescriptions, item);
            if (count > maxCount) {
                maxCount = count;
                mostCommon = item;
            }
        }

        return mostCommon;
    }
}