 package com.simvel.pokemon;

import com.simvel.pokemon.domain.GameState;

import java.util.HashMap;
import java.util.Map;

public class PromptBuilder3
{
    public static String actPrompt(GameState gameState)
    {
        return """
            You are an agent in a system that plays Pokémon Blue. Your job is to decide what action to chose.
            
            Generated json response
            {
                "motivation": "I want to keep moving into the large build, I now see a door and should proceed towards it",
                "actions": ["down", "down"]
            }
            The actions must be a list of these values: up, down, left, right, A, B, start, select. Keep the list below 5 or so actions
            
            Here is your current task:
            %s
            """
            .formatted(guide.get(gameState.location()));
    }

    private static final Map<String, String> guide = new HashMap<>();
    static {
        guide.put("Red's house (second floor)", "Go down the stairs, which are located on the upper right side of the room. You use the stairs by having the player character overlap with the stair tile. Ask yourself, where is the stair? If the stair is to the left, you must move left, etc.");
        guide.put("Red's house (first floor)", "Exit the house by going on top of any of the red rug tiles on south edge of the room and pressing down. Ask yourself, where is the red rug? If the red rug is to the left, you must move left, etc.");
        guide.put("Pallet Town", "Go right and then up to the tall grass where professor Oak will stop you and escort you into his lab after you pressed A or B through the dialogue. Ask yourself, where is the tall grass? If the tall grass is to the left, you must move left, etc.\"");
        guide.put("Professor Oak's Lab", "Finish the dialogue. When no dialogue is present and all three pokéballs are on the table, face right and take a pokéball. Do not give it a nickname. When the dialogue is gone, and less than three pokéball are on the table, exit down south by going on the floor tiles between the book shelves below. Ask yourself, where is the gap between the bookshelves? If the gap between the bookshelves is to the left, you must move left, etc.");
    }
}
