package com.simvel.pokemon.domain;

import java.util.List;

public record Round(int i, GameState gameState, String sense, List<String> actions, String motivation) implements StoryElement
    {
        @Override
        public String toString()
        {
            return """
                round %s
                game state: %s
                sensory data:\n%s
                actions taken: %s
                motivation: %s
                --------
                """.formatted(i, gameState, sense, actions, motivation);
        }
    }