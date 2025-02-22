package com.simvel.pokemon.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record VisionResponse2(List<List<String>> grid, Map<String, String> keys, boolean overworld) implements VisionResponse {}