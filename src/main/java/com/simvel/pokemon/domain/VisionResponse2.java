package com.simvel.pokemon.domain;

import java.util.List;
import java.util.Map;

public record VisionResponse2(List<List<String>> grid, Map<String, String> keys, boolean overworld) implements VisionResponse {}