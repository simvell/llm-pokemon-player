package com.simvel.pokemon.domain;

import java.util.List;
import java.util.Map;

public record GameState(String location, List<Pokemon> pokemonRoster, String facingDirection, PlayerPosition playerPosition, Map<String, Boolean> walkableTiles)
{
}
