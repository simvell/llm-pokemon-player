package com.simvel.pokemon;

import dev.langchain4j.data.message.*;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.vertexai.VertexAiGeminiChatModel;

import java.awt.*;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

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
                Execution descriptions: %s
                """.formatted(i, policy, String.join("\n\n", descriptions));
        }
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
                .modelName(MODEL_ID)
                .maxOutputTokens(200)
                .build();

            boolean planningRound = executionRounds.isEmpty() || executionRounds.getLast().descriptions.size() > 10;

            ImageContent img = ImageContent.from(base64Data, "image/png");

            int start = Math.max(executionRounds.size() - 5, 0);
            String plannerPrompt = """
                You are trying to beat Pokémon Blue. You are currently in planner mode so your job is to restructure the plan so that you can produce viable policy for the executor mode.
                The executor mode will work ONLY based on its current game screen and policy in a time window of about 10 steps. Do not assume that it knows anything about the grand plan.
                            
                Available resources:
                - The image data which shows current game state
                - Your knowledge: \n %s
                - Your hierarchical plan: \n %s
                - The log of the last 50 steps made by the executor along with the policies the steps abided: \n %s
                            
                Think for a while and then output this:
                {
                    knowledge: (Revised knowledge here. Stay below 4000 words. Be accurate and keep everything relevant. Omitted knowledge is lost forever)
                    plan: (Revised plan here. Stay below 500 words. Be conservative with changes)
                    policy: (Policy for the upcoming 10ish steps here. Stay below 500 words. Be instructive)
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
                - The current execution round's policy and execution descriptions if any: \n %s
                            
                Think for a while and then output this:
                {
                    action: (One of the actions: up, down, left, right, A, B, start, select)
                    description: (Max 50 word description of why you chose that action given the game screen and policy at hand)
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
            }
            else
            {
                TextContent txt = TextContent.from(executorPrompt);
                ChatMessage from = UserMessage.from(img, txt);
                response = executionModel.chat(from);
            }

            System.out.println(response.aiMessage().text());
            Thread.sleep(100_000);
        }
    }
}