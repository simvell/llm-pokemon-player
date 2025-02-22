package com.simvel.pokemon;

import com.simvel.pokemon.domain.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static com.simvel.pokemon.domain.WorldModel2.tokenGrid;
import static com.simvel.pokemon.domain.WorldModel2.tokenIdGrid;

public class PromptBuilder
{
    public static String createPrompt(PromptType promptType, VisionType visionType, List<ExecutionRound> executionRounds, Map<String, String> data, VisionResponse visionResponse)
    {
        String imageContextDescription = getImageContextDescription(visionType);

        int start = Math.max(executionRounds.size() - 8, 0);
        return switch (promptType)
        {
            case PLAN -> """
                You are trying to beat Pokémon Blue. You are currently in planner mode so your job is to restructure the plan so that you can produce viable policy for the executor mode.
                The executor mode will work ONLY based on its current game screen and policy in a time window of about 10 steps. Do not assume that it knows anything about the grand plan.
                            
                Think for a while and then end your response with this json:
                {
                    "knowledge": {
                        "gameState": String,
                        "location": String,
                        "learnings": String,
                        "surprises": String,
                        "history": String
                    },
                    "plan": {
                        "longTerm": String,
                        "mediumTerm": String,
                        "shortTerm": String
                    },
                    "policy": String
                }
                                
                knowledge: (be accurate and keep everything relevant because omitted knowledge is lost forever)
                    gameState: Things like your pokemon and item stats
                    location: Description of your location in two levels of detail. Overall region and approximate position in the region
                    learnings: Reflections on how you should construct policy for the executor based on how well it achieved what you set out to achieve. Reflections on how well you are understanding the game. Reflections on how well you are structuring this knowledge data. Try to always keep improving and be critical of prior beliefs, evaluate how a very skilled player would have thought and try to emulate it
                    surprises: A comma separated list of things that you did not anticipate about the game that may be good to know
                    history: A log of planned milestones achieved so far. Basically, put completed planned objectives here which helps make updated plans
                plan: (revised plan here)
                    longTerm: Comma separated. Example: "go to next city, evolve charmander to charizard"
                    mediumTerm: Comma separated. Example: "beat this trainer, go to pokecenter and heal up"
                    shortTerm: Comma separated. Example: "get rattata to low hp and try catch it, switch sandshrew to primary pokemon"
                policy: Policy string to give the executor for the upcoming 8ish steps here. Be instructive but do NOT provide exact action sequences
                                
                Available resources, for context:
                1. Your current knowledge and learnings: \n %s
                2. Your current plan: \n %s
                3. The log of the last 8 rounds and the executor's descriptions along with the policies the steps abided: \n %s
                4. %s
                """.formatted(
                data.getOrDefault("knowledge", "empty"),
                data.getOrDefault("plan", "empty"),
                executionRounds.subList(start, executionRounds.size()),
                imageContextDescription
            );
            case SEE -> """
            You are trying to beat Pokémon Blue. You are currently in vision mode so your job is just to create a reduced representation of what you see, which is then used by the plan and act modes
            
            If the entire world is the overworld (no dialogue, menu, or battle is present), describe the view holistically. Then, make an elaborate description of each of the 10x9 grid tiles, outlined by the red lines. Finally, output a list of lists grid of symbolic labels and keys corresponding to these symbols
            
            Example:
            {
                "grid": [
                    ["G", "G", "G", "G", "G", "G", "G", "G", "G", "G"],
                    ["B", "B", "G", "G", "G", "G", "B", "B", "B", "B"],
                    ["B", "B", "G", "G", "G", "G", "B", "B", "B", "B"],
                    ["B", "B", "G", "G", "G", "S", "B", "D", "B", "B"],
                    ["G", "G", "G", "G", "P", "G", "G", "G", "G", "G"],
                    ["G", "G", "G", "G", "G", "G", "G", "G", "G", "G"],
                    ["G", "N", "G", "G", "B", "B", "B", "B", "B", "B"],
                    ["F", "S", "G", "G", "G", "B", "B", "B", "B", "B"],
                    ["G", "G", "G", "G", "G", "B", "B", "B", "B", "B"]
                ],
                "keys": {
                    "P": "Player",
                    "B": "House",
                    "D": "Door",
                    "G": "Grass",
                    "S": "Sign,
                    "N": "NPC,
                    "F": "Fence"
                }
            }
            
            Note that the player is always on row 5 column 5.
            
            Available resources, for context:
            1. %s
            """.formatted(imageContextDescription);
            case ACT -> """
            You are trying to beat Pokémon Blue. You are currently in execution mode so your job is just to follow the current policy produced by the planner mode.
            
            Think for a while, consider already taken actions, and then end your response this json (remember to adhere to json rules with appropriate punctuation etc):
            {
                "description": {
                    "reflection": String,
                    "motivation": String
                },
                "action": String
            }
            
            description: Taking into account the game screen, the policy at hand, and what previous executions during the current round described, answer these questions in one sentence each:
                reflection: What you think happened since the last execution (if there has been one)? Assume that the action did take place and remember that, in case you notice that the state has not changed at all, this does not mean that the game is malfunctioning, but rather that you are trying to do something like walking into a boundary or interacting with something that is not interactable
                motivation: What do you aim to achieve with your action?
            action: One of the actions: up, down, left, right, A, B, start, select
            
            Available resources, for context:
            1. The current execution round's policy and execution descriptions if any: \n %s
            2. The vision data from the vision model: %s
            """.formatted(
                executionRounds.isEmpty() ? "empty" : executionRounds.getLast(),
                visionResponse
            );
        };
    }

    public static String createPrompt(PromptType promptType, VisionType visionType, List<ExecutionRound> executionRounds, Map<String, String> data, WorldModel worldModel)
    {
        String imageContextDescription = getImageContextDescription(visionType);

        int start = Math.max(executionRounds.size() - 8, 0);
        return switch (promptType)
        {
            case PLAN -> """
                You are trying to beat Pokémon Blue. You are currently in planner mode so your job is to restructure the plan so that you can produce viable policy for the executor mode.
                The executor mode will work ONLY based on its current game screen and policy in a time window of about 10 steps. Do not assume that it knows anything about the grand plan.
                            
                Think for a while and then end your response with this json:
                {
                    "knowledge": {
                        "gameState": String,
                        "location": String,
                        "learnings": String,
                        "surprises": String,
                        "history": String
                    },
                    "plan": {
                        "longTerm": String,
                        "mediumTerm": String,
                        "shortTerm": String
                    },
                    "policy": String
                }
                                
                knowledge: (be accurate and keep everything relevant because omitted knowledge is lost forever)
                    gameState: Things like your pokemon and item stats
                    location: Description of your location in two levels of detail. Overall region and approximate position in the region
                    learnings: Reflections on how you should construct policy for the executor based on how well it achieved what you set out to achieve. Reflections on how well you are understanding the game. Reflections on how well you are structuring this knowledge data. Try to always keep improving and be critical of prior beliefs, evaluate how a very skilled player would have thought and try to emulate it
                    surprises: A comma separated list of things that you did not anticipate about the game that may be good to know
                    history: A log of planned milestones achieved so far. Basically, put completed planned objectives here which helps make updated plans
                plan: (revised plan here)
                    longTerm: Comma separated. Example: "go to next city, evolve charmander to charizard"
                    mediumTerm: Comma separated. Example: "beat this trainer, go to pokecenter and heal up"
                    shortTerm: Comma separated. Example: "get rattata to low hp and try catch it, switch sandshrew to primary pokemon"
                policy: Policy string to give the executor for the upcoming 8ish steps here. Be instructive but do NOT provide exact action sequences
                                
                Available resources, for context:
                1. Your current knowledge and learnings: \n %s
                2. Your current plan: \n %s
                3. The log of the last 8 rounds and the executor's descriptions along with the policies the steps abided: \n %s
                4. %s
                """.formatted(
                data.getOrDefault("knowledge", "empty"),
                data.getOrDefault("plan", "empty"),
                executionRounds.subList(start, executionRounds.size()),
                imageContextDescription
            );
            case SEE -> """
            You are trying to beat Pokémon Blue. You are currently in vision mode so your job is just to create a reduced representation of what you see, which is then used by the plan and act modes
            
            If the entire world is the overworld (no dialogue, menu, or battle is present), describe the view holistically. Then, make an elaborate description of each of the 10x9 grid tiles, outlined by the red lines. Finally, output a list of lists grid of symbolic labels and keys corresponding to these symbols
            
            Example with the exact json format to follow (do not invent new fields):
            {
                "grid": [
                    ["G", "G", "G", "G", "G", "G", "G", "G", "G", "G"],
                    ["B", "B", "G", "G", "G", "G", "B", "B", "B", "B"],
                    ["B", "B", "G", "G", "G", "G", "B", "B", "B", "B"],
                    ["B", "B", "G", "G", "G", "S", "B", "D", "B", "B"],
                    ["G", "G", "G", "G", "P", "G", "G", "G", "G", "G"],
                    ["G", "G", "G", "G", "G", "G", "G", "G", "G", "G"],
                    ["G", "N", "G", "G", "B", "B", "B", "B", "B", "B"],
                    ["F", "S", "G", "G", "G", "B", "B", "B", "B", "B"],
                    ["G", "G", "G", "G", "G", "B", "B", "B", "B", "B"]
                ],
                "keys": {
                    "P": "Player",
                    "B": "House",
                    "D": "Door",
                    "G": "Grass",
                    "S": "Sign,
                    "N": "NPC,
                    "F": "Fence"
                }
                "overworld": true
            }
            
            "overworld" should ONLY be set to true if no dialogue, no menu, no battle scenery or anything is present. You should be certain that the character is free to move
            
            Note that the player is always on row 5 column 5.
            
            Available resources, for context:
            1. %s
            """.formatted(imageContextDescription);
            case ACT -> """
            You are trying to beat Pokémon Blue. You are currently in execution mode so your job is just to follow the current policy produced by the planner mode.
            
            Think for a while, consider already taken actions, and then end your response this json (remember to adhere to json rules with appropriate punctuation etc):
            {
                "description": {
                    "reflection": String,
                    "motivation": String
                },
                "action": String
            }
            
            description: Taking into account the game screen, the policy at hand, and what previous executions during the current round described, answer these questions in one sentence each:
                reflection: What you think happened since the last execution (if there has been one)? Assume that the action did take place and remember that, in case you notice that the state has not changed at all, this does not mean that the game is malfunctioning, but rather that you are trying to do something like walking into a boundary or interacting with something that is not interactable
                motivation: What do you aim to achieve with your action?
            action: One of the actions: up, down, left, right, A, B, start, select
            
            Available resources, for context:
            1. The current execution round's policy and execution descriptions if any: \n %s
            2. World model: \n%s
            """.formatted(
                executionRounds.isEmpty() ? "empty" : executionRounds.getLast(),
                worldModel
            );
        };
    }

    public static String createPrompt(PromptType promptType, VisionType visionType, List<ExecutionRound> executionRounds, Map<String, String> data, WorldModel2 worldModel, List<WorldModel2.Tile> observedGrid)
    {
        String imageContextDescription = getImageContextDescription(visionType);

        int start = Math.max(executionRounds.size() - 8, 0);
        return switch (promptType)
        {
            case PLAN -> """
                You are trying to beat Pokémon Blue. You are currently in planner mode so your job is to restructure the plan so that you can produce viable policy for the executor mode.
                The executor mode will work ONLY based on its current game screen and policy in a time window of about 10 steps. Do not assume that it knows anything about the grand plan.
                            
                Think for a while and then end your response with this json:
                {
                    "knowledge": {
                        "gameState": String,
                        "location": String,
                        "learnings": String,
                        "surprises": String,
                        "history": String
                    },
                    "plan": {
                        "longTerm": String,
                        "mediumTerm": String,
                        "shortTerm": String
                    },
                    "policy": String
                }
                                
                knowledge: (be accurate and keep everything relevant because omitted knowledge is lost forever)
                    gameState: Things like your pokemon and item stats
                    location: Description of your location in two levels of detail. Overall region and approximate position in the region
                    learnings: Reflections on how you should construct policy for the executor based on how well it achieved what you set out to achieve. Reflections on how well you are understanding the game. Reflections on how well you are structuring this knowledge data. Try to always keep improving and be critical of prior beliefs, evaluate how a very skilled player would have thought and try to emulate it
                    surprises: A comma separated list of things that you did not anticipate about the game that may be good to know
                    history: A log of planned milestones achieved so far. Basically, put completed planned objectives here which helps make updated plans
                plan: (revised plan here)
                    longTerm: Comma separated. Example: "go to next city, evolve charmander to charizard"
                    mediumTerm: Comma separated. Example: "beat this trainer, go to pokecenter and heal up"
                    shortTerm: Comma separated. Example: "get rattata to low hp and try catch it, switch sandshrew to primary pokemon"
                policy: Policy string to give the executor for the upcoming 8ish steps here. Be instructive but do NOT provide exact action sequences
                                
                Available resources, for context:
                1. Your current knowledge and learnings: \n %s
                2. Your current plan: \n %s
                3. The log of the last 8 rounds and the executor's descriptions along with the policies the steps abided: \n %s
                4. %s
                """.formatted(
                data.getOrDefault("knowledge", "empty"),
                data.getOrDefault("plan", "empty"),
                executionRounds.subList(start, executionRounds.size()),
                imageContextDescription
            );
            case SEE -> """
            You are trying to beat Pokémon Blue. You are currently in vision mode so your job is just to make the world view more accurate, which is then used by the plan and act modes
            
            If the entire world is the overworld (no dialogue, menu, or battle is present), describe the view holistically. Then, make an elaborate description of each of the 10x9 grid tiles, outlined by the red lines.
            The overworld structure has already been tokenized by grouping similar tiles. The tokenized can only see superficial similarity and has no idea what the tiles represent in the game. The grid of the tokens of the current game view is supplied below. This grid determines the structure of the view, so your job is to use the image supplied structured token grid to describe the tokens through their keys
            
            Example response with the exact json format to follow (do not invent new fields):
            {
                "keys": {
                    "a8ea61f9": "Player",
                    "494ec3f7": "House",
                    "5b3cbb1b": "Door",
                    "8f872d06": "Grass",
                    "e19b3501": "Sign,
                    "b12b4dd6": "NPC,
                    "43a0cb98": "Fence"
                }
                "overworld": true
            }
            
            "overworld" should ONLY be set to true if no dialogue, no menu, no battle scenery or anything is present. You should be certain that the character is free to move
            Note that the token on row 5 column 5 should always be the player character
            
            Available resources, for context:
            1. The input image
            2. The grid structure:
            %s
            3. Already established tokens: None
            """.formatted(tokenIdGrid(observedGrid).stream().map(innerList -> String.join(" ", innerList)).collect(Collectors.joining("\n")));
            case ACT -> """
            You are trying to beat Pokémon Blue. You are currently in execution mode so your job is just to follow the current policy produced by the planner mode.
            
            Think for a while, consider already taken actions, and then end your response this json (remember to adhere to json rules with appropriate punctuation etc):
            {
                "description": {
                    "reflection": String,
                    "motivation": String
                },
                "action": String
            }
            
            description: Taking into account the game screen, the policy at hand, and what previous executions during the current round described, answer these questions in one sentence each:
                reflection: What you think happened since the last execution (if there has been one)? Assume that the action did take place and remember that, in case you notice that the state has not changed at all, this does not mean that the game is malfunctioning, but rather that you are trying to do something like walking into a boundary or interacting with something that is not interactable
                motivation: What do you aim to achieve with your action?
            action: One of the actions: up, down, left, right, A, B, start, select
            
            Available resources, for context:
            1. The current execution round's policy and execution descriptions if any: \n %s
            2. World model: \n%s
            """.formatted(
                executionRounds.isEmpty() ? "empty" : executionRounds.getLast(),
                tokenGrid(observedGrid).stream().map(innerList -> innerList.stream().map(WorldModel2.Tile::toString).collect(Collectors.joining(" "))).collect(Collectors.joining("\n"))
            );
        };
    }

    private static String getImageContextDescription(VisionType visionType)
    {
        return switch (visionType)
        {
            case SINGLE -> "The image data at the end of this prompt which shows current game view";
            case MAGNIFIED -> "The data of two images at the end of this prompt which shows current game view, and a magnified view of only the player and its immediate surroundings (relevant when in overworld). The magnified view shows the four squares that can be moved to along with the four diagonally adjacent squares";
            case GRID -> "The image data at the end of this prompt which shows current game view divided up into 10x9 grids";
        };
    }
}
