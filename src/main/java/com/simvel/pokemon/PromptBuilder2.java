package com.simvel.pokemon;

import com.simvel.pokemon.domain.*;

import java.util.List;

public class PromptBuilder2
{
    public static String visionPrompt(String observedGrid)
    {
        return """
            You are a vision agent in a system that plays Pokémon Blue. Your job is to provide qualitative data of what is on the game screen at this moment.
            Some preprocessing has already been done. This preprocessing has divided up the image and tokenized elements in a 10x9 grid and grouped similar tokens.
            This has been done to not overwhelm the system into trying to find every extractable detail in a single forward pass.
            
            If the player appears to be walking freely in the overworld (no dialogue, menu, or battle is present), your job is to consider the game screen, along with the tokenized grid, and provide a map describing what each token represents in natural language. This means that we can store game screens in a few characters of text, allowing other agents to make intelligent actions and reflections without relying on thousands of high fidelity images.
            If, however, the player is not walking freely in the overworld (dialogue, menu, or battle is present), your job is to provide a free text description of the screen. What situation is displayed, what options are available, what option is selected, what text is present, any anything else relevant. Ignore the token grid and the keys in the response in this case.
            
            The following are some examples where we give some available resources followed by an example response for that case:
            
            Example 1:
            
            The token grid:
            A1B2 A1B2 56B8 56B8 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2
            C3D4 C3D4 56B8 56B8 A1B2 A1B2 C3D4 C3D4 C3D4 C3D4
            C3D4 C3D4 A1B2 A1B2 A1B2 A1B2 C3D4 C3D4 C3D4 C3D4
            C3D4 C3D4 A1B2 A1B2 A1B2 E5F6 C3D4 1A2B C3D4 C3D4
            A1B2 A1B2 A1B2 A1B2 3C4D A1B2 A1B2 A1B2 A1B2 A1B2
            A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2
            A1B2 5E6F A1B2 A1B2 C3D4 C3D4 C3D4 C3D4 C3D4 C3D4
            7A8B E5F6 A1B2 A1B2 A1B2 C3D4 C3D4 C3D4 C3D4 C3D4
            A1B2 56B8 56B8 A1B2 A1B2 C3D4 C3D4 C3D4 C3D4 C3D4
            
            [some image of overworld]
            
            Generated json response (Note that the player is always on row 5 column 5. Also note that different tokens can represent the same thing):
            {
                "description": "",
                "keys": {
                    "3C4D": "Player",
                    "C3D4": "House",
                    "1A2B": "Door",
                    "A1B2": "Grass",
                    "56B8": "Grass",
                    "E5F6": "Sign",
                    "5E6F": "NPC",
                    "7A8B": "Fence"
                }
            }
            
            Example 2:
            
            The token grid:
            [some irrelevant grid]
            
            [some image of a menu]
            
            Generated json response
            {
                "description": "The menu of current pokémon is displayed. The pokémon in order are: lvl 11 Bulbasaur (full hp), lvl 7 Rattata (half hp). Rattata is selected"
            }
            
            Example 3:
            
            The token grid:
            [some irrelevant grid]
            
            [some image of a battle]
            
            Generated json response
            {
                "description": "In battle. Jolteon is facing enemy Kakuna. Jolteon has full hp, Kakuna has about 20%% hp. Displaying current options: Row 1: FIGHT, pkmn. Row 2: ITEM, RUN. ITEM is currently selected."
            }
            
            So for this current round, you must work with the image data and this input:
            The token grid:
            %s
            """.formatted(observedGrid);
    }

    public static String actPrompt(List<Round> story, String tokenGridAndKeysAndDescription)
    {
        return """
            You are an agent in a system that plays Pokémon Blue. Your job is to decide what action to chose.
            Rather than acting based on series of game screens, the history is condensed into a story of rounds, or summaries of rounds if they are old
            
            The following are some examples where we give some available resources followed by an example response for that case:
            
            Example 1:
            
            [some previous rounds]
            --------
            round 230
            view:
            Token grid:
            A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2
            C3D4 C3D4 A1B2 A1B2 A1B2 A1B2 C3D4 C3D4 C3D4 C3D4
            C3D4 C3D4 A1B2 A1B2 A1B2 A1B2 C3D4 C3D4 C3D4 C3D4
            C3D4 C3D4 A1B2 A1B2 A1B2 E5F6 C3D4 1A2B C3D4 C3D4
            A1B2 A1B2 A1B2 A1B2 3C4D A1B2 A1B2 A1B2 A1B2 A1B2
            A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2
            A1B2 5E6F A1B2 A1B2 C3D4 C3D4 C3D4 C3D4 C3D4 C3D4
            7A8B E5F6 A1B2 A1B2 A1B2 C3D4 C3D4 C3D4 C3D4 C3D4
            A1B2 A1B2 A1B2 A1B2 A1B2 C3D4 C3D4 C3D4 C3D4 C3D4
            
            keys: {
                3C4D: Player
                C3D4: House
                1A2B: Door
                A1B2: Grass
                56B8: Grass
                E5F6: Sign
                5E6F: NPC
                7A8B: Fence
            }
            description: The middle of a town, probably Pallet Town. Two houses, only one is fully visible
            actions: left, down, down
            motivation: I want to find a door to the large building below since the two other houses are explored and did not seem to advance the story
            --------
            current round
            view:
            Token grid:
            C3D4 C3D4 C3D4 A1B2 A1B2 A1B2 A1B2 C3D4 C3D4
            1A2B C3D4 C3D4 A1B2 A1B2 A1B2 E5F6 C3D4 1A2B
            A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2
            A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2
            A1B2 A1B2 5E6F A1B2 3C4D C3D4 C3D4 C3D4 C3D4
            7A8B 7A8B E5F6 A1B2 A1B2 C3D4 C3D4 C3D4 C3D4
            A1B2 A1B2 A1B2 A1B2 A1B2 C3D4 C3D4 C3D4 C3D4
            A1B2 A1B2 A1B2 A1B2 A1B2 C3D4 C3D4 C3D4 C3D4
            35C1 56B8 56B8 A1B2 A1B2 C3D4 1A2B C3D4 C3D4
            
            keys: {
                3C4D: Player
                C3D4: Building
                1A2B: Door
                A1B2: Grass
                56B8: Ground
                E5F6: Sign
                5E6F: NPC
                7A8B: Fence
                35C1: Water
            }
            description: Overworld view of a part of a town. Big building to the right, might be a gym. Some water appears to be peeking in at the bottom left
            
            Generated json response
            {
                "motivation": "I want to keep moving into the large build, I now see a door and should proceed towards it",
                "actions": ["down", "down"]
            }
            
            Please remember that your vision is not perfect. If something seems strange, do not assume that the game is complicated or glitchy, but rather that your vision and object recognition is imperfect. But note that the tokens themselves are deterministic, even if what they are mapped to can vary
            The actions must be a list of these values: up, down, left, right, A, B, start, select. Keep the list below 5 or so actions
            
            So for this current round, you must work with this input:
            %s
            current round
            %s
            Image data of the game screen can is also supplied
            """.formatted(story, tokenGridAndKeysAndDescription);
    }
}
