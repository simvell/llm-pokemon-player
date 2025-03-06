package com.simvel.pokemon.domain;

public record GameState(String location, PokemonRoster pokemonRoster, String facingDirection, PlayerPosition playerPosition, WalkableTiles walkableTiles)
{
}
