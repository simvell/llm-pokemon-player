package com.simvel.pokemon.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties
public record Episode(int episodeIndex, int startChapter, int endChapter, String episodeSummary) implements StoryElement
    {
        @Override
        public String toString()
        {
            return """
                Episode %s (Chapters %s to %s)
                
                %s
                --------
                """.formatted(episodeIndex, startChapter, endChapter, episodeSummary);
        }
    }