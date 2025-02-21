package com.simvel.pokemon.domain;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public record ExecutionRound(int i, String policy, List<String> descriptions)
    {
        @Override
        public String toString()
        {
            return """
                Execution round %s
                Policy: %s
                Execution descriptions so far: %s
                """.formatted(i, policy, IntStream.range(0, descriptions.size())
                .mapToObj(i -> "Action " + (i + 1) + ": " + descriptions.get(i))
                .collect(Collectors.joining("\n")));
        }
    }