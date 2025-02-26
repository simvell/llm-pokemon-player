package com.simvel.pokemon.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties
public record Chapter(int chapterIndex, int startRound, int endRound, String chapterSummary) implements StoryElement
    {
        @Override
        public String toString()
        {
            return """
                Chapter %s (rounds %s to %s)
                
                %s
                --------
                """.formatted(chapterIndex, startRound, endRound, chapterSummary);
        }
    }