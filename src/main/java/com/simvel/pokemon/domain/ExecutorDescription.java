package com.simvel.pokemon.domain;

public record ExecutorDescription(String reflection, String motivation)
    {
        @Override
        public String toString()
        {
            return """
                Reflection: %s
                Motivation: %s
                """.formatted(reflection, motivation);
        }
    }