package com.simvel.pokemon.domain;

public record VisionResponse1(String grid, String keys, String dialogue) implements VisionResponse
    {
        @Override
        public String toString()
        {
            return """
                Grid: %s
                Keys: %s
                Dialogue: %s
                """.formatted(grid, keys, dialogue);
        }
    }