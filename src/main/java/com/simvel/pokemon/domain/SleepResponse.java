package com.simvel.pokemon.domain;

public record SleepResponse(String summary, String criticism, String theory)
{
    @Override
    public String toString()
    {
        return
            "summary: " + summary + '\n' +
            "criticism: " + criticism + '\n' +
            "theory: " + theory + '\n';
    }
}