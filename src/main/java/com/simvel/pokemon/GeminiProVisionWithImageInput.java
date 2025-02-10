package com.simvel.pokemon;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.data.message.*;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.vertexai.VertexAiGeminiChatModel;

import java.awt.*;
import java.awt.event.KeyEvent;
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
    private static final String MODEL_ID_THINKING = "gemini-2.0-flash-thinking-exp-01-21";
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
                .mapToObj(i -> i + ". " + descriptions.get(i))
                .collect(Collectors.joining("\n")));
        }
    }

    private record PlannerResponse(String knowledge, String plan, String policy)
    {
    }

    private record ExecutorResponse(String action, String description)
    {
    }

    public static void main(String[] args) throws Exception
    {
        // We have one executor and one chief
        // Every step, the executor
        // Every 10 steps, the chief steps in to refine the plan

        while (true)
        {
            Rectangle rectangle = new Rectangle(50, 200, 850, 750);
            ScreenCapture screenCapture = new ScreenCapture(rectangle);
            String base64Data = screenCapture.captureScreen();

            ChatLanguageModel plannerModel = VertexAiGeminiChatModel.builder()
                .project(PROJECT_ID)
                .location(LOCATION)
                .modelName(MODEL_ID_THINKING)
                .maxOutputTokens(8193)
                .build();

            ChatLanguageModel executionModel = VertexAiGeminiChatModel.builder()
                .project(PROJECT_ID)
                .location(LOCATION)
                .modelName(MODEL_ID_THINKING)
                .maxOutputTokens(500)
                .build();

            boolean planningRound = executionRounds.isEmpty() || executionRounds.getLast().descriptions.size() > 5;

            ImageContent img = ImageContent.from(base64Data, "image/png");

            int start = Math.max(executionRounds.size() - 5, 0);
            String plannerPrompt = """
                You are trying to beat Pokémon Blue. You are currently in planner mode so your job is to restructure the plan so that you can produce viable policy for the executor mode.
                The executor mode will work ONLY based on its current game screen and policy in a time window of about 10 steps. Do not assume that it knows anything about the grand plan.
                            
                Available resources:
                - The image data which shows current game state
                - Your knowledge and learnings: \n %s
                - Your hierarchical plan: \n %s
                - The log of the last 50 steps made by the executor along with the policies the steps abided: \n %s
                            
                Think for a while and then output this:
                {
                    "knowledge": (Revised knowledge string here. Stay below 4000 words. Be accurate and keep everything relevant. Omitted knowledge is lost forever)
                    "plan": (Revised plan string here. Stay below 500 words. Be conservative with changes)
                    "policy": (Policy string for the upcoming 5 steps here. Stay below 500 words. Be instructive)
                }
                """.formatted(
                data.getOrDefault("knowledge", "empty"),
                data.getOrDefault("plan", "empty"),
                executionRounds.subList(start, executionRounds.size())
            );

            String executorPrompt = """
                You are trying to beat Pokémon Blue. You are currently in execution mode so your job is just to follow the current policy produced by the planner mode.
                
                Available resources:
                - The image data which shows current game state
                - The current execution round's policy and execution descriptions if any: \n\n %s
                            
                Think for a while and then output this:
                {
                    "action": (One of the actions: up, down, left, right, A, B, start, select)
                    "description": (Max 50 word description string of why you chose that action given the game screen and policy at hand)
                }
                """.formatted(
                executionRounds.isEmpty() ? "empty" : executionRounds.getLast()
            );

            ChatResponse response;
            if (planningRound)
            {
                TextContent txt = TextContent.from(plannerPrompt);
                ChatMessage from = UserMessage.from(img, txt);
                response = plannerModel.chat(from);
                System.out.println(response.aiMessage().text());
                String jsonText = extractJson(response.aiMessage().text());
                System.out.println(jsonText);
                PlannerResponse plannerResponse = new ObjectMapper().readValue(jsonText, PlannerResponse.class);

                data.put("knowledge", plannerResponse.knowledge);
                data.put("plan", plannerResponse.policy);
                int executionRoundNumber = executionRounds.isEmpty() ? 0 : executionRounds.getLast().i();
                executionRounds.add(new ExecutionRound(executionRoundNumber + 1, plannerResponse.policy, new ArrayList<>()));
            }
            else
            {
                TextContent txt = TextContent.from(executorPrompt);
                ChatMessage from = UserMessage.from(img, txt);
                System.out.println(executorPrompt);
                response = executionModel.chat(from);
                System.out.println(response.aiMessage().text());
                String jsonText = extractJson(response.aiMessage().text());
                System.out.println(jsonText);
                ExecutorResponse executorResponse = new ObjectMapper().readValue(jsonText, ExecutorResponse.class);

                // Perform the action using the dedicated Robot function.
                performAction(executorResponse.action);
                executionRounds.getLast().descriptions.add(executorResponse.description);
            }

            Thread.sleep(10_000);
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
            robot.delay(100);
            robot.keyRelease(keyCode);
            System.out.println("Performed action: " + action);
        } catch (AWTException e) {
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
        throw new IllegalArgumentException("No valid JSON object found in input.");
    }
}