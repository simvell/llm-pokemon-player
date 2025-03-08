package com.simvel.pokemon.domain;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public record GameState(String location, List<Pokemon> pokemonRoster, String facingDirection, PlayerPosition playerPosition, Map<String, Boolean> walkableTiles)
{
        @Override
        public String toString()
        {
            String walkableDirections = walkableTiles.entrySet().stream()
                .filter(Map.Entry::getValue)
                .map(Map.Entry::getKey)
                .collect(Collectors.joining(", "));

            return String.format("location: %s\npokemon roster: %s\nfacing direction: %s\ncurrent position: (%d,%d)\nwalkable directions: %s",
                location,
                pokemonRoster,
                facingDirection,
                playerPosition.x(), playerPosition.y(),
                walkableDirections);
        }
}
