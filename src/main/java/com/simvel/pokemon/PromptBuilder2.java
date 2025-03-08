package com.simvel.pokemon;

import com.simvel.pokemon.domain.*;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class PromptBuilder2
{
    public static String visionPrompt(String observedGrid)
    {
        return """
            You are a vision agent in a system that plays Pokémon Blue. Your job is to provide qualitative data of what is on the game screen at this moment.
            Some preprocessing has already been done. This preprocessing has divided up the image and tokenized elements in a 10x9 grid and grouped similar tokens.
            This has been done to not overwhelm the system into trying to find every extractable detail in a single forward pass.
            
            If the player appears to be walking freely in the overworld (no dialogue, menu, or battle is present), your job is to consider the game screen, along with the tokenized grid, and provide a map describing what each token represents in natural language. This means that we can store game screens in a few characters of text, allowing other agents to make intelligent actions and reflections without relying on thousands of high fidelity images
            If, however, the player is not walking freely in the overworld (dialogue, menu, or battle is present), your job is to consider the game screen, and only provide a free text description of the screen. What situation is displayed, what options are available, what option is selected, what text is present, any anything else relevant. Ignore the token grid and the keys in the response in this case.
            
            Note that the token grid is organized such that the top row represents the top row of the screen, etc.
            
            The following are some examples where we give some available resources followed by an example response for that case:
            
            Example 1:
            
            The token grid:
            (6,8)0b31 (7,8)0b31 (8,8)a165 (9,8)118c (10,8)cbd5 (11,8)0aa9 (12,8)0aa9 (13,8)0aa9 (14,8)0aa9 (15,8)4a19\s
            (6,9)c376 (7,9)80ea (8,9)118c (9,9)a165 (10,9)5020 (11,9)d27d (12,9)d27d (13,9)d27d (14,9)d27d (15,9)59ad\s
            (6,10)d478 (7,10)d478 (8,10)a165 (9,10)118c (10,10)a7ba (11,10)a765 (12,10)1c06 (13,10)1c06 (14,10)1c06 (15,10)cc96\s
            (6,11)78e9 (7,11)78e9 (8,11)118c (9,11)a165 (10,11)ccba (11,11)a765 (12,11)ea6a (13,11)a765 (14,11)a765 (15,11)bf1f\s
            (6,12)a165 (7,12)118c (8,12)a165 (9,12)118c (10,12)202d (11,12)0b31 (12,12)8777 (13,12)0b31 (14,12)0b31 (15,12)0b31\s
            (6,13)118c (7,13)a165 (8,13)118c (9,13)a165 (10,13)c376 (11,13)c376 (12,13)c376 (13,13)80ea (14,13)c376 (15,13)c376\s
            (6,14)f710 (7,14)c405 (8,14)0b31 (9,14)0b31 (10,14)d478 (11,14)d478 (12,14)d478 (13,14)d478 (14,14)7df7 (15,14)7df7\s
            (6,15)4367 (7,15)eb72 (8,15)0b31 (9,15)0b31 (10,15)78e9 (11,15)78e9 (12,15)78e9 (13,15)78e9 (14,15)7df7 (15,15)7df7\s
            (6,16)4367 (7,16)eb72 (8,16)0b31 (9,16)0b31 (10,16)0b31 (11,16)0b31 (12,16)0b31 (13,16)0b31 (14,16)0b31 (15,16)0b31
            
            [some image of overworld]
            
            Generated json response (Note that the player is always on row 5 column 5. Also note that different tokens can represent the same thing):
            {
                "keys": {
                    "202d": "Player",
                    "0b31": "Building",
                    "a165": "Grass",
                    "118c": "Grass",
                    "c376": "Roof",
                    "d478": "Roof",
                    "78e9": "Roof",
                    "8777": "NPC",
                    "4a19": "Sign"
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
            
            So for this current round, you must work with the image data and this corresponding token grid:
            The token grid:
            %s
            """.formatted(observedGrid);
    }

    public static String actPrompt(List<StoryElement> story, String gameState)
    {
        return """
            You are an agent in a system that plays Pokémon Blue. Your job is to decide what action to chose.
            Rather than acting based on series of game screens, the history is condensed into a story of rounds, or summaries of rounds if they are old.
            
            Your goal is to reach and defeat Brock. Here is the step by step guide, which we will always provide you in every prompt:
            %s
            
            The following are some examples where we give some available resources followed by an example response for that case:
            
            Example 1:
            
            [some previous rounds]
            --------
            round 230
            Game state: location: Pallet Town
            actions: left, down, down
            motivation: I want to find a door to the large building below since the two other houses are explored and did not seem to advance the story
            --------
            current round
            Game state: location: Pallet Town
            
            Generated json response
            {
                "motivation": "I want to keep moving into the large build, I now see a door and should proceed towards it",
                "actions": ["down", "down"]
            }
            
            The actions must be a list of these values: up, down, left, right, A, B, start, select. Keep the list below 5 or so actions
            The purpose of "motivation" is partly to give you some tokens to think out loud, but a requirement is that your actions must be REASONABLE. State what solid historical knowledge you base the choice of actions on. Exploratory actions are fine, but you must show that you have not tried this. Badly motivated actions may be denied by a jury
            Please remember that your vision is not perfect. If something seems strange, do not assume that the game is complicated or glitchy, but rather that your vision and object recognition is imperfect
            If in the overworld, think of a tile you want to reach. If that tile is to the left, move to the left, etc. Also, in the overworld, your view is only a subsection of the map, it is a scrolling view. Your movements cause the entire view to be shifted
            
            So for this current round, you must work with this input:
            %s
            current round
            Game state: %s
            """.formatted(stageOne, story.isEmpty() ? "Fresh game, no story yet" : story, gameState);
    }

    public static String actPrompt(List<StoryElement> story, GameState gameState, String tokenGridAndKeysAndDescription)
    {
        return """
            You are an agent in a system that plays Pokémon Blue. Your job is to decide what action to chose.
            Rather than acting based on series of game screens, the history is condensed into a story of rounds, or summaries of rounds if they are old.
            
            Note that the token grid is organized such that the top row represents the top row of the screen, etc.
            
            Your goal is to reach and defeat Brock. Here is the step by step guide, which we will always provide you in every prompt:
            %s
            
            The following are some examples where we give some available resources followed by an example response for that case:
            
            Example 1:
            
            [some previous rounds]
            --------
            round 230
            actions: left, down, down
            motivation: I want to move along the wall because I haven't explored that corner of the room
            --------
            current round
            view:
            Token grid:
            (-5,2)0476 (-4,2)0476 (-3,2)2904 (-2,2)2904 (-1,2)2904 (0,2)4252 (1,2)2904 (2,2)2904 (3,2)2904 (4,2)2904
            (-5,3)0476 (-4,3)0476 (-3,3)2904 (-2,3)2904 (-1,3)2904 (0,3)c6af (1,3)2904 (2,3)2904 (3,3)2904 (4,3)2904
            (-5,4)0476 (-4,4)0476 (-3,4)d6a2 (-2,4)2904 (-1,4)2904 (0,4)1af8 (1,4)2904 (2,4)2904 (3,4)1a71 (4,4)2904
            (-5,5)0476 (-4,5)0476 (-3,5)b308 (-2,5)2904 (-1,5)2904 (0,5)2904 (1,5)2904 (2,5)2904 (3,5)2367 (4,5)2904
            (-5,6)0476 (-4,6)0476 (-3,6)0476 (-2,6)0476 (-1,6)0476 (0,6)0476 (1,6)0476 (2,6)0476 (3,6)0476 (4,6)0476
            (-5,7)0476 (-4,7)0476 (-3,7)0476 (-2,7)0476 (-1,7)0476 (0,7)0476 (1,7)0476 (2,7)0476 (3,7)0476 (4,7)0476
            (-5,8)0476 (-4,8)0476 (-3,8)0476 (-2,8)0476 (-1,8)0476 (0,8)0476 (1,8)0476 (2,8)0476 (3,8)0476 (4,8)0476
            (-5,9)0476 (-4,9)0476 (-3,9)0476 (-2,9)0476 (-1,9)0476 (0,9)0476 (1,9)0476 (2,9)0476 (3,9)0476 (4,9)0476
            (-5,10)0476 (-4,10)0476 (-3,10)0476 (-2,10)0476 (-1,10)0476 (0,10)0476 (1,10)0476 (2,10)0476 (3,10)0476 (4,10)0476
            
            keys: {
                "1af8": "Player",
                "2904": "Floor",
                "0476": "Wall",
                "4252": "TV",
                "c6af": "PC",
                "d6a2": "Bed",
                "1a71": "Plant",
                "b308": "Bed sheet",
                "2367": "Pot"
            }
            description: Overworld view of a part of a town. Big building to the right, might be a gym. Some water appears to be peeking in at the bottom left
            
            Generated json response
            {
                "motivation": "I want to keep moving into the large build, I now see a door and should proceed towards it",
                "actions": ["down", "down"]
            }
            
            The purpose of "motivation" is partly to give you some tokens to think out loud, but a requirement is that your actions must be REASONABLE. State what solid historical knowledge you base the choice of actions on. Exploratory actions are fine, but you must show that you have not tried this. Badly motivated actions may be denied by a jury
            Please remember that your vision is not perfect. If something seems strange, do not assume that the game is complicated or glitchy, but rather that your vision and object recognition is imperfect. But note that the tokens themselves are deterministic, even if what they are mapped to can vary
            The actions must be a list of these values: %s, A, B, start, select. Keep the list below 5 or so actions
            If in the overworld, think of a tile you want to reach. If that tile is to the left, move to the left, this reduces the x coordinate. If that tile is down, move down, this increases the y coordinate. So do note that y is flipped, so down or bottom means high y. Top and up means low y. Also, in the overworld, your view is only a subsection of the map, it is a scrolling view. Your movements cause the entire view to be shifted
            You can only interact with things (pressing A) when facing in a direction that is not walkable. Thus, it is futile to attempt to press A in the overworld if the direction you are facing is walkable.
            The facing direction is only relevant for when you want to interact with something. Walkable directions tells you what directions are available to walk to, regardless of facing direction.
            
            So for this current round, you must work with this input:
            %s
            current round
            Game state: %s
            %s
            """.formatted(stageOne, Stream.of("up", "down", "left", "right").filter(s -> gameState.walkableTiles().get(s)).collect(Collectors.joining(", ")), story.isEmpty() ? "Fresh game, no story yet" : story, gameState, tokenGridAndKeysAndDescription);
    }

    public static String sleepPrompt(List<StoryElement> story, int startRound, int endRound)
    {
        return """
            You are an agent in a system that plays Pokémon Blue. Your are a sleep agent, meaning that you take in the raw log of rounds and compact them and derive learnings from them
            Each round details what was seen, as well as what actions were taken and why
            
            The following is an example where we give some available resources followed by an example response for that case:
  
            Example 1:
            
            Generated json response
            {
                "summary": "I managed to reach the lower floor by exiting through the stairs. They did not require interacting. I explored the new floor and talked to mom. I found the exit on the southern wall. It was not marked by a door or a symbol. A lot of observations said that token e4ba was an exit, which was false",
                "criticism": "The agent isn't trying to compare past and current tokens maps, and isn't taking into account what tokens are walkable and not. If they did, they would see that they overshot targets sometimes and walked into f27e, which is clearly a wall or out of bounds of some wort",
                "theory": "The agent should probably analyse past rounds more and observe changes. Knowing when progress has been made is just as important as finding what gives progress"
            }
            
            Your objective is not just to summarise but to be a critic. Do NOT be dogmatic and cling to your beliefs. If one segment claims one thing, but multiple others contradict this, clarify what the new belief is. Proving a hypothesis is valuable, but remember to discard them if they do not deliver, and trying things you do NOT think works, and verifying those beliefs, is equally valuable
            
            Here is the full story so far. Please summarise the rounds (from %s to %s). These will then be removed and replaced by a chapter, given by your response:
            %s
            """.formatted(startRound, endRound, story);
    }

    public static String deepSleepPrompt(List<StoryElement> story, int startChapter, int endChapter)
    {
        return """
            You are an agent in a system that plays Pokémon Blue. Your are a deep sleep agent, meaning that you take in the raw log of chapters and rounds and compact the chapters them and derive learnings from them
            Each round details what was seen, as well as what actions were taken and why
            
            The following are some examples where we give some available resources followed by an example response for that case:
  
            Generated json response
            {
                "summary": String,
                "criticism": String,
                "theory": String
            }
            
            Your objective is not just to summarise but to be a critic. Do NOT be dogmatic and cling to your beliefs. If one segment claims one thing, but multiple others contradict this, clarify what the new belief is. Proving a hypothesis is valuable, but remember to discard them if they do not deliver, and trying things you do NOT think works, and verifying those beliefs, is equally valuable
            
            Here is the full story so far. Please summarise all the chapters (from %s to %s). These will then be removed and replaced by an episode, given by your response:
            %s
            """.formatted(startChapter, endChapter, story);
    }


    static String stageOne = "Here's a highly detailed step-by-step guide describing how to navigate from the player's bedroom at the start of Pokémon Blue, to Brock's gym in Pewter City, assuming minimal visual recognition capabilities for your AI:\n" +
        "\n" +
        "---\n" +
        "\n" +
        "### Starting Location: Player’s Bedroom (Second Floor of House in Pallet Town)\n" +
        "\n" +
        "1. **Leaving the Bedroom:**\n" +
        "   - Identify the staircase graphic located at the top-right corner of the room.\n" +
        "   - Move onto the staircase graphic, which transitions you to the first floor.\n" +
        "\n" +
        "2. **Exiting the House (First Floor):**\n" +
        "   - On the first floor, move directly downward (south) until encountering the door graphic at the bottom of the screen.  \n" +
        "   - The door graphic appears as an empty rectangular space on the southern wall.  \n" +
        "   - Move through the door graphic to exit the house and enter Pallet Town.\n" +
        "\n" +
        "### Pallet Town (Exterior):\n" +
        "\n" +
        "3. **Initiating Oak’s Event (Leaving Pallet Town):**\n" +
        "   - From the house’s front door, head towards a visible gap between fences at the top of the town.\n" +
        "   - Crossing into this gap initiates an automatic cutscene where Professor Oak appears and takes the player automatically to his laboratory.\n" +
        "\n" +
        "4. **Inside Oak’s Laboratory (Getting Starter Pokémon):**\n" +
        "   - After the cutscene, you appear automatically inside Oak’s lab.\n" +
        "   - Walk upwards (north) to reach the upper end of the lab, identifying Professor Oak's sprite located centrally in the room.\n" +
        "   - Interact with Professor Oak’s sprite to trigger a scripted event where you choose your starter Pokémon.\n" +
        "   - After obtaining the starter Pokémon and battling your rival, exit the lab by heading southward through the clearly visible door graphic at the southern wall.\n" +
        "\n" +
        "### Traveling to Viridian City:\n" +
        "\n" +
        "5. **Leaving Pallet Town (Second Attempt):**\n" +
        "   - After exiting Oak’s lab, again move northward, aiming at the same gap in the fence at the northern end of Pallet Town.\n" +
        "   - Proceed through this gap into the grassy route (Route 1).\n" +
        "\n" +
        "6. **Navigating Route 1:**\n" +
        "   - Move generally northward through patches of tall grass graphics (which trigger random battles) until reaching an area with clear pathways between grass patches.\n" +
        "   - Continue following the open pathways northward, avoiding larger grass patches if possible, until encountering a signpost graphic on the way.\n" +
        "   - Keep traveling northward beyond this signpost, which confirms correct direction, until you see building graphics at the northern edge indicating arrival at Viridian City.\n" +
        "\n" +
        "### Viridian City (First Visit):\n" +
        "\n" +
        "7. **Passing Through Viridian City:**\n" +
        "   - Upon entering Viridian City from the south, head directly northward.\n" +
        "   - Identify and avoid buildings (squared structures), and continue northward until encountering a path leading clearly upwards through the city center.\n" +
        "   - Continue northward until reaching an old man sprite lying horizontally on the road, initially blocking passage to the north exit.  \n" +
        "   - Complete a mandatory action (returning briefly to Pallet Town after receiving Oak’s Parcel from the Mart) to clear this obstacle:\n" +
        "     - **Sub-step**:  \n" +
        "       - Identify and enter the \"Mart\" building graphic (located eastward, a distinct building with a sign graphic next to its door).\n" +
        "       - Interact with the shopkeeper sprite behind the counter inside the Mart.\n" +
        "       - Return southward back through Route 1 to Pallet Town, entering Oak's Lab again to deliver the parcel (triggered automatically when interacting with Oak).\n" +
        "       - After delivering the parcel, leave the lab, proceed northward once again through Route 1, back into Viridian City.\n" +
        "\n" +
        "8. **Second Arrival at Viridian City (After Parcel Delivery):**\n" +
        "   - Move northward again to the previously blocked road.  \n" +
        "   - The old man sprite is now standing upright, and interaction triggers a catching tutorial event (can be quickly dismissed).\n" +
        "\n" +
        "9. **Exiting Viridian City (Northward to Route 2):**\n" +
        "   - From the tutorial location, continue directly northward along the main pathway through Viridian City, exiting the city limits at the clearly visible northern gap in the tree line graphics.\n" +
        "\n" +
        "### Route 2 (Towards Viridian Forest):\n" +
        "\n" +
        "10. **Traveling on Route 2:**\n" +
        "    - Continue heading directly northward, following clear open paths between grass patches.\n" +
        "    - Eventually encounter a building graphic with a clearly visible entrance at the northern end of Route 2.\n" +
        "    - Move into this entrance graphic to transition into Viridian Forest entrance building.\n" +
        "\n" +
        "11. **Navigating Viridian Forest Entrance Building:**\n" +
        "    - Move northward through the building's interior until encountering another clearly visible exit doorway graphic on the opposite end.\n" +
        "    - Exit through this graphic into Viridian Forest.\n" +
        "\n" +
        "### Viridian Forest:\n" +
        "\n" +
        "12. **Navigating Viridian Forest (Maze-like Area):**\n" +
        "    - Move generally northward, identifying pathways between tree graphics that form walls.\n" +
        "    - Follow clear paths, often heading eastward first, then northward, then westward, always guided by the open pathways rather than grass or dense tree tiles.\n" +
        "    - Identify and pass trainer sprites, avoiding or battling them as necessary.\n" +
        "    - Eventually, reach the northern building exit graphic clearly visible at the forest's far northern end.\n" +
        "\n" +
        "13. **Exiting Viridian Forest:**\n" +
        "    - Move northward through the clearly visible building graphic, transitioning into the exit building for Viridian Forest.\n" +
        "\n" +
        "14. **Passing Through Exit Building (Viridian Forest to Pewter City):**\n" +
        "    - Move northward through this small interior area, exiting via the clearly visible doorway at the northern end into Route 2 (north section).\n" +
        "\n" +
        "### Route 2 (North Section, Approaching Pewter City):\n" +
        "\n" +
        "15. **Route 2 (Short Northern Part):**\n" +
        "    - Move directly northward through a short grassy pathway, continuing until encountering a visible city boundary and buildings at the northern edge, indicating Pewter City.\n" +
        "\n" +
        "### Pewter City:\n" +
        "\n" +
        "16. **Entering Pewter City:**\n" +
        "    - Upon entering Pewter City from the south, move directly northward.\n" +
        "    - The city has buildings positioned clearly around paths; continue straight upward until reaching a large, clearly distinct gym building graphic.\n" +
        "    - The gym building is located toward the northwest section of Pewter City, recognizable by a unique front entrance graphic (distinctive rectangular shape with sign graphic near the entrance).\n" +
        "\n" +
        "17. **Entering Brock’s Gym:**\n" +
        "    - Approach the gym’s distinct door graphic and move onto it, transitioning the player inside Brock’s Gym.\n" +
        "\n" +
        "---\n" +
        "\n" +
        "You have now successfully guided the AI from the starting room all the way to Brock’s gym entrance, without assuming detailed tile recognition or exact positioning.";
}
