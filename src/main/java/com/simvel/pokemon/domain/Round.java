package com.simvel.pokemon.domain;

import java.util.List;

public record Round(int i, String sense, List<String> actions, String motivation) implements StoryElement
    {
        @Override
        public String toString()
        {
            return """
                round %s
                view:\n%s
                actions taken: %s
                motivation: %s
                --------
                """.formatted(i, sense, actions, motivation);
        }
    }