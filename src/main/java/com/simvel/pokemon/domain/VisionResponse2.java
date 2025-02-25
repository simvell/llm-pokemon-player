package com.simvel.pokemon.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record VisionResponse2(Map<String, String> keys, String description) implements VisionResponse
{
    @Override
    public String toString()
    {
        return "VisionResponse2{" +
            "keys=" + keys +
            ", description='" + description + '\'' +
            '}';
    }
}