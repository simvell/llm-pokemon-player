package com.simvel.pokemon;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.data.message.*;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.vertexai.VertexAiGeminiChatModel;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public class GeminiProVisionWithImageInput
{
    // gcloud init
    // gcloud auth application-default login
    private static final String LOCATION = "us-central1";
    //gemini-2.0-flash-thinking-exp-01-21
    //gemini-2.0-flash-001
    private static final String MODEL_ID = "gemini-2.0-flash-001";
    //private static final String MODEL_ID_THINKING = "gemini-2.0-flash-thinking-exp-01-21";
    private static final String MODEL_ID_THINKING = "gemini-2.0-pro-exp-02-05";
    private static final String PROJECT_ID = "shining-sol-450516-g4";

    private static final Map<String, String> data = new HashMap<>();
    private static final List<ExecutionRound> executionRounds = new LinkedList<>();
    private record ExecutionRound(int i, String policy, List<String> descriptions)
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

    private record PlannerResponse(PlannerKnowledge knowledge, PlannerPlan plan, String policy)
    {
    }
    private record PlannerKnowledge(String gameState, String location, String learnings, String surprises, String history)
    {
    }
    private record PlannerPlan(String longTerm, String mediumTerm, String shortTerm)
    {
    }
    private record ExecutorResponse(String action, ExecutorDescription description)
    {
    }
    private record ExecutorDescription(String see, String reflection, String motivation)
    {
        @Override
        public String toString()
        {
            return """
                See: %s
                Reflection: %s
                Motivation: %s
                """.formatted(see, reflection, motivation);
        }
    }

    public static void main(String[] args) throws JsonProcessingException
    {
        boolean openAiEnabled = false;

        ChatLanguageModel openApiModel = OpenAiChatModel.builder()
            .modelName("o1-preview")
            .apiKey(System.getenv("OPENAI_API_KEY"))
            .build();

        ChatLanguageModel plannerModel = openAiEnabled ? openApiModel : VertexAiGeminiChatModel.builder()
            .project(PROJECT_ID)
            .location(LOCATION)
            .modelName(MODEL_ID_THINKING)
            .maxOutputTokens(8192)
            .build();

        ChatLanguageModel executionModel = openAiEnabled ? openApiModel : VertexAiGeminiChatModel.builder()
            .project(PROJECT_ID)
            .location(LOCATION)
            .modelName(MODEL_ID_THINKING)
            .maxOutputTokens(8192)
            .build();


        while (true)
        {
            Rectangle rectangle = new Rectangle(50, 200, 830, 750);
            ScreenCapture screenCapture = new ScreenCapture(rectangle);
            String base64Data;
            try
            {
                base64Data = screenCapture.captureScreen();
            } catch (AWTException e)
            {
                throw new RuntimeException(e);
            }

            boolean planningRound = executionRounds.isEmpty() || executionRounds.getLast().descriptions.size() > 8;

            ImageContent img = ImageContent.from(base64Data, "image/png");

            int start = Math.max(executionRounds.size() - 8, 0);
            String plannerPrompt = """
                You are trying to beat Pokémon Blue. You are currently in planner mode so your job is to restructure the plan so that you can produce viable policy for the executor mode.
                The executor mode will work ONLY based on its current game screen and policy in a time window of about 10 steps. Do not assume that it knows anything about the grand plan.
                            
                Think for a while, taking into account the resources above, and then output this json:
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
                4. The image data at the end of this prompt which shows current game view
                """.formatted(
                data.getOrDefault("knowledge", "empty"),
                data.getOrDefault("plan", "empty"),
                executionRounds.subList(start, executionRounds.size())
            );

            String executorPrompt = """
                You are trying to beat Pokémon Blue. You are currently in execution mode so your job is just to follow the current policy produced by the planner mode.
                
                Think for a while, consider already taken actions, and then output this json:
                {
                    "description": {
                        "see": String
                        "reflection": String
                        "motivation": String
                    }
                    "action": String
                }
                
                description: Taking into account the game screen, the policy at hand, and what previous executions during the current round described, answer these questions in one sentence each:
                    see: What you see in the image? Be excruciatingly precise in terms of the character's alignments, is dialogue is present, what seems to be selected, and more
                    reflection: What you think happened since the last execution (if there has been one)? Assume that the action did take place and remember that, in case you notice that the state has not changed at all, this does not mean that the game is malfunctioning, but rather that you are trying to do something like walking into a boundary or interacting with something that is not interactable
                    motivation: What do you aim to achieve with your action?
                action: One of the actions: up, down, left, right, A, B, start, select
                
                Available resources, for context:
                1. The current execution round's policy and execution descriptions if any: \n %s
                2. The image data at the end of this prompt which shows current game view
                """.formatted(
                executionRounds.isEmpty() ? "empty" : executionRounds.getLast()
            );

            ChatResponse response;
            TextContent txt;
            String jsonRes;
            if (planningRound)
            {
                txt = TextContent.from(plannerPrompt);
                ChatMessage from = UserMessage.from(txt, img);
                response = plannerModel.chat(from);
                jsonRes = extractJson(response.aiMessage().text());
                logToFile(txt.text(), jsonRes);
                PlannerResponse plannerResponse = new ObjectMapper().readValue(jsonRes, PlannerResponse.class);

                data.put("knowledge", plannerResponse.knowledge.toString());
                data.put("plan", plannerResponse.plan.toString());
                int executionRoundNumber = executionRounds.isEmpty() ? 0 : executionRounds.getLast().i();
                executionRounds.add(new ExecutionRound(executionRoundNumber + 1, plannerResponse.policy, new ArrayList<>()));
            }
            else
            {
                txt = TextContent.from(executorPrompt);
                ChatMessage from = UserMessage.from(txt, img);
                response = executionModel.chat(from);
                jsonRes = extractJson(response.aiMessage().text());
                logToFile(txt.text(), jsonRes);
                ExecutorResponse executorResponse = new ObjectMapper().readValue(jsonRes, ExecutorResponse.class);

                performAction(executorResponse.action);
                executionRounds.getLast().descriptions.add(executorResponse.description.toString());
            }

            System.out.println(jsonRes);

            try
            {
                Thread.sleep(2_000);
            } catch (InterruptedException e)
            {
                throw new RuntimeException(e);
            }
        }
    }

    private static void performAction(String action) {
        try {
            Robot robot = new Robot();
            int keyCode;
            // For actions that are all lowercase we can use toLowerCase() for easy mapping.
            switch (action.toLowerCase()) {
                case "up":
                    keyCode = KeyEvent.VK_W;
                    break;
                case "down":
                    keyCode = KeyEvent.VK_S;
                    break;
                case "left":
                    keyCode = KeyEvent.VK_A;
                    break;
                case "right":
                    keyCode = KeyEvent.VK_D;
                    break;
                case "start":
                    // "start" is mapped to "return" (the Enter key)
                    keyCode = KeyEvent.VK_ENTER;
                    break;
                case "select":
                    keyCode = KeyEvent.VK_SPACE;
                    break;
                default:
                    // For "A" and "B" we want case sensitivity.
                    if (action.equals("A")) {
                        keyCode = KeyEvent.VK_L;
                    } else if (action.equals("B")) {
                        keyCode = KeyEvent.VK_K;
                    } else {
                        throw new IllegalArgumentException("Unknown action: " + action);
                    }
            }
            // Press the key, delay for 100 milliseconds, and then release it.
            robot.keyPress(keyCode);
            robot.delay(150);
            robot.keyRelease(keyCode);
            System.out.println("Performed action: " + action);
        } catch (AWTException e) {
            e.printStackTrace();
        }
    }

    private static void logToFile(String prompt, String response) {
        try (PrintWriter out = new PrintWriter(new FileWriter("log.txt", true))) {
            out.println("Prompt:");
            out.println(prompt);
            out.println("\nResponse:");
            out.println(response);
            out.println("\n----------------------------------------\n");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static String extractJson(String input) {
        // Remove code fences if present (e.g., ```json ... ```)
        input = input.trim();
        if (input.startsWith("```")) {
            // Remove the first line and the last line
            int firstLineBreak = input.indexOf("\n");
            int lastFence = input.lastIndexOf("```");
            if (firstLineBreak != -1 && lastFence != -1 && lastFence > firstLineBreak) {
                input = input.substring(firstLineBreak, lastFence).trim();
            }
        }
        // Find first '{' and last '}' and extract that substring
        int start = input.indexOf("{");
        int end = input.lastIndexOf("}");
        if (start >= 0 && end >= 0 && end > start) {
            return input.substring(start, end + 1);
        }
        throw new IllegalArgumentException("No valid JSON object found in input: \n %s".formatted(input));
    }
}