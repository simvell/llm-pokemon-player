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
            A1B2 A1B2 56B8 56B8 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2
            C3D4 C3D4 56B8 56B8 A1B2 A1B2 C3D4 C3D4 C3D4 C3D4
            C3D4 C3D4 A1B2 A1B2 A1B2 A1B2 C3D4 C3D4 C3D4 C3D4
            C3D4 C3D4 A1B2 A1B2 A1B2 E5F6 C3D4 1A2B C3D4 C3D4
            A1B2 A1B2 A1B2 A1B2 3C4D A1B2 A1B2 A1B2 A1B2 A1B2
            A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2
            A1B2 5E6F A1B2 A1B2 A1B2 C3D4 C3D4 C3D4 C3D4 C3D4
            7A8B E5F6 A1B2 A1B2 A1B2 C3D4 C3D4 C3D4 C3D4 C3D4
            A1B2 56B8 56B8 A1B2 A1B2 C3D4 C3D4 C3D4 C3D4 C3D4
            
            [some image of overworld]
            
            Generated json response (Note that the player is always on row 5 column 5. Also note that different tokens can represent the same thing):
            {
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
            view:
            Token grid:
            A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2
            C3D4 C3D4 A1B2 A1B2 A1B2 A1B2 C3D4 C3D4 C3D4 C3D4
            C3D4 C3D4 A1B2 A1B2 A1B2 A1B2 C3D4 C3D4 C3D4 C3D4
            C3D4 C3D4 A1B2 A1B2 A1B2 E5F6 C3D4 1A2B C3D4 C3D4
            A1B2 A1B2 A1B2 A1B2 3C4D A1B2 A1B2 A1B2 A1B2 A1B2
            A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2 A1B2
            A1B2 5E6F A1B2 A1B2 A1B2 C3D4 C3D4 C3D4 C3D4 C3D4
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
            description: The middle of a town, probably Pallet Town. Three houses, only one is fully visible. There are some sign posts and an NPC but not much else. The player might be facing to the right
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
            
            The purpose of "motivation" is partly to give you some tokens to think out loud, but a requirement is that your actions must be REASONABLE. State what solid historical knowledge you base the choice of actions on. Exploratory actions are fine, but you must show that you have not tried this. Badly motivated actions may be denied by a jury
            Please remember that your vision is not perfect. If something seems strange, do not assume that the game is complicated or glitchy, but rather that your vision and object recognition is imperfect. But note that the tokens themselves are deterministic, even if what they are mapped to can vary
            The actions must be a list of these values: %s, A, B, start, select. Keep the list below 5 or so actions
            If in the overworld, think of a tile you want to reach. If that tile is to the left, move to the left. If that tile is up, move up. Don't be afraid to overshoot. Also, in the overworld, your view is only a subsection of the map, it is a scrolling view. Your movements cause the entire view to be shifted
            You can only interact with things (pressing A) when facing in a direction that is not walkable. Thus, it is futile to attempt to press A in the overworld if the direction you are facing is walkable.
            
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
            
            Note that the token grid is organized such that the top row represents the top row of the screen, etc.
            
            The following is an example where we give some available resources followed by an example response for that case:
  
            Example 1:
            
            Chapter 1 (covering rounds 0 to 9)
            
            "summary": " I appear to have been in a room. Most likely the starting room, but could also be a Pokécenter. I have tried to talk to the NPC, but some observations mention that this is a plant. No dialogue was seen. Pressing start seemed to open the menu, which could be closed by pressing start again. The exit appears to be to the left but multiple tries failed so there might be something wrong with the perception.",
            "criticism": "The agent did not explore anything at all. Almost all move were left. The agent pressed A in order to interact and when given no dialogue, it assumed that it needs to keep mashing A, which is silly. It make excuses for retrying by blaming the token descriptions not being perfect",
            "theory": "I think moving towards a specified token is better than just moving and hoping something good happens. Maybe we should try with proximity before trying to interact or face the token properly"
            --------
            [rounds 10 to 19]
            --------
            round 19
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
            
            Generated json response
            {
                "summary": "I managed to reach the lower floor by exiting through the stairs. They did not require interacting. I explored the new floor and talked to mom. I found the exit on the southern wall. It was not marked by a door or a symbol. A lot of observations said that token e4ba was an exit, which was false",
                "criticism": "The agent isn't trying to compare past and current tokens maps, and isn't taking into account what tokens are walkable and not. If they did, they would see that they overshot targets sometimes and walked into f27e, which is clearly a wall or out of bounds of some wort",
                "theory": "The agent should probably analyse past rounds more and observe changes. Knowing when progress has been made is just as important as finding what gives progress"
            }
            
            Your objective is not just to summarise but to be a critic. Do NOT be dogmatic and cling to your beliefs. Proving a hypothesis is valuable, but remember to discard them if they do not deliver, and trying things you do NOT think works, and verifying those beliefs, is equally valuable
            
            Here is the full story so far. Please summarise the rounds (from %s to %s). These will then be removed and replaced by a chapter, given by your response:
            %s
            """.formatted(startRound, endRound, story);
    }

    public static String deepSleepPrompt(List<StoryElement> story, int startChapter, int endChapter)
    {
        return """
            You are an agent in a system that plays Pokémon Blue. Your are a deep sleep agent, meaning that you take in the raw log of chapters and rounds and compact the chapters them and derive learnings from them
            Each round details what was seen, as well as what actions were taken and why
            
            Note that the token grid is organized such that the top row represents the top row of the screen, etc.
            
            The following are some examples where we give some available resources followed by an example response for that case:
  
            Generated json response
            {
                "summary": String,
                "criticism": String,
                "theory": String
            }
            
            Your objective is not just to summarise but to be a critic. Do NOT be dogmatic and cling to your beliefs. Proving a hypothesis is valuable, but remember to discard them if they do not deliver, and trying things you do NOT think works, and verifying those beliefs, is equally valuable.
            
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
        "   - Move toward and onto the staircase graphic, which transitions you to the first floor.\n" +
        "\n" +
        "2. **Exiting the House (First Floor):**\n" +
        "   - On the first floor, move directly downward (south) until encountering the door graphic at the bottom of the screen.  \n" +
        "   - The door graphic appears as an empty rectangular space on the southern wall.  \n" +
        "   - Move through the door graphic to exit the house and enter Pallet Town.\n" +
        "\n" +
        "### Pallet Town (Exterior):\n" +
        "\n" +
        "3. **Initiating Oak’s Event (Leaving Pallet Town):**\n" +
        "   - From the house’s front door, head northward, aiming towards a visible gap between fences at the top of the town.\n" +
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
