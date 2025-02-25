package com.simvel.pokemon.domain;

import java.util.*;

public class Tile {
        private final String id;
        private final List<String> base64Representation;
        private final Map<String, Integer> descriptionCounts;
        private Boolean walkable;
        private Boolean statik;
        private Boolean interactable;
        private Boolean portal;

        public Tile(String base64Representation) {
            this.id = UUID.randomUUID().toString().split("-")[0];;
            this.base64Representation = new ArrayList<>();
            this.base64Representation.add(base64Representation);
            this.descriptionCounts = new HashMap<>();
            this.walkable = null;
            this.statik = null;
            this.interactable = null;
            this.portal = null;
        }

        public void merge(Tile tileToMerge)
        {
            this.base64Representation.addAll(tileToMerge.getBase64Representation());
        }

        public Map<String, Integer> getDescriptionCounts() {
            return descriptionCounts;
        }

        public List<String> getBase64Representation()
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

        public String getMostCommonDescription()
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