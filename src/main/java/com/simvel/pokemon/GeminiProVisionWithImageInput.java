package com.simvel.pokemon;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.data.message.*;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.vertexai.VertexAiGeminiChatModel;
import org.jetbrains.annotations.NotNull;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

public class GeminiProVisionWithImageInput
{
    // gcloud init
    // gcloud auth application-default login
    private static final String LOCATION = "us-central1";
    //gemini-2.0-flash-thinking-exp-01-21
    //gemini-2.0-flash-001
    private static final String MODEL_ID = "gemini-2.0-flash-001";
    private static final String MODEL_ID_THINKING = "gemini-2.0-flash-thinking-exp-01-21";
    //private static final String MODEL_ID_THINKING = "gemini-2.0-pro-exp-02-05";
    private static final String PROJECT_ID = "shining-sol-450516-g4";
    private static final Map<String, String> data = new HashMap<>();
    private static final List<ExecutionRound> executionRounds = new LinkedList<>();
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
    public record VisionResponse(String grid, String keys, String dialogue)
    {
        @Override
        public String toString()
        {
            return """
                Grid: %s
                Keys: %s
                Dialogue: %s
                """.formatted(grid, keys, dialogue);
        }
    }
    private record ExecutorDescription(String reflection, String motivation)
    {
        @Override
        public String toString()
        {
            return """
                Reflection: %s
                Motivation: %s
                """.formatted(reflection, motivation);
        }
    }

    public static void main(String[] args) throws JsonProcessingException
    {
        delay(4_000);
        boolean openAiEnabled = false;
        VisionType visionType = VisionType.MAGNIFIED;

        ChatLanguageModel openApiModel = OpenAiChatModel.builder()
            .modelName("o1-preview")
            .apiKey(System.getenv("OPENAI_API_KEY"))
            .build();

        ChatLanguageModel model = openAiEnabled ? openApiModel : VertexAiGeminiChatModel.builder()
            .project(PROJECT_ID)
            .location(LOCATION)
            .modelName(MODEL_ID_THINKING)
            .maxOutputTokens(8192)
            .build();

        while (true)
        {
            List<ImageContent> img = getImageContents(visionType);

            boolean planningRound = executionRounds.isEmpty() || executionRounds.getLast().descriptions.size() > 8;

            Optional<String> jsonResVision;
            Optional<String> jsonRes;
            if (planningRound)
            {
                jsonRes = askModel(model, img, PromptBuilder.createPrompt(PromptType.PLAN, visionType, executionRounds, data, null));
                if (extracted(jsonRes)) continue;
                PlannerResponse plannerResponse = new ObjectMapper().readValue(jsonRes.get(), PlannerResponse.class);

                data.put("knowledge", plannerResponse.knowledge.toString());
                data.put("plan", plannerResponse.plan.toString());
                int executionRoundNumber = executionRounds.isEmpty() ? 0 : executionRounds.getLast().i();
                executionRounds.add(new ExecutionRound(executionRoundNumber + 1, plannerResponse.policy, new ArrayList<>()));
            }
            else
            {
                jsonResVision = askModel(model, img, PromptBuilder.createPrompt(PromptType.SEE, visionType, executionRounds, null, null));
                if (extracted(jsonResVision)) continue;
                VisionResponse visionResponse = new ObjectMapper().readValue(jsonResVision.get(), VisionResponse.class);
                jsonRes = askModel(model, List.of(), PromptBuilder.createPrompt(PromptType.ACT, visionType, executionRounds, null, visionResponse));
                if (extracted(jsonRes)) continue;
                ExecutorResponse executorResponse = new ObjectMapper().readValue(jsonRes.get(), ExecutorResponse.class);

                performAction(executorResponse.action);
                executionRounds.getLast().descriptions.add(executorResponse.description.toString() + "\n" +  visionResponse);
            }

            delay(1_000);
        }
    }

    private static boolean extracted(Optional<String> jsonRes)
    {
        if (jsonRes.isEmpty())
        {
            delay(5_000);
            return true;
        }
        return false;
    }

    private static void delay(int ms)
    {
        try
        {
            Thread.sleep(ms);
        } catch (InterruptedException e)
        {
            throw new RuntimeException(e);
        }
    }

    @NotNull
    private static Optional<String> askModel(ChatLanguageModel model, List<ImageContent> img, String prompt)
    {
        TextContent txt = TextContent.from(prompt);
        List<Content> contents = Stream.concat(Stream.of(txt), img.stream()).toList();
        ChatMessage userMessage = UserMessage.from(contents);
        ChatResponse response;
        try
        {
            response = model.chat(userMessage);
        }
        catch (RuntimeException e)
        {
            return Optional.empty();
        }
        String jsonRes = extractJson(response.aiMessage().text());
        logToFile(txt.text(), jsonRes);
        System.out.println(jsonRes);
        return Optional.of(jsonRes);
    }

    public enum VisionType
    {
        SINGLE, MAGNIFIED
    }

    public enum PromptType
    {
        PLAN, SEE, ACT
    }

    @NotNull
    private static List<ImageContent> getImageContents(VisionType visionType)
    {
        List<Rectangle> rectangles = new ArrayList<>();
        List<ImageContent> images = new ArrayList<>();

        switch (visionType)
        {
            case SINGLE -> rectangles.add(new Rectangle(50, 200, 830, 750));
            case MAGNIFIED ->
            {
                rectangles.add(new Rectangle(50, 200, 830, 750));
                rectangles.add(new Rectangle(245, 415, 285, 290));
            }
        }

        for (Rectangle rectangle : rectangles)
        {
            ScreenCapture screenCapture = new ScreenCapture(rectangle);
            String base64Data;
            try
            {
                base64Data = screenCapture.captureScreen("pic" + rectangle.getX());
            } catch (AWTException e)
            {
                throw new RuntimeException(e);
            }
            ImageContent img = ImageContent.from(base64Data, "image/png", ImageContent.DetailLevel.HIGH);
            images.add(img);
        }

        return images;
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
                    if (action.equalsIgnoreCase("A")) {
                        keyCode = KeyEvent.VK_L;
                    } else if (action.equalsIgnoreCase("B")) {
                        keyCode = KeyEvent.VK_K;
                    } else {
                        System.out.println("No action");
                        keyCode = 0;
                    }
            }
            if (keyCode != 0)
            {
                robot.keyPress(keyCode);
                robot.delay(150);
                robot.keyRelease(keyCode);
                System.out.println("Performed action: " + action);
            }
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

    private static String extractJson(String input)
    {
        input = sanitizeJsonString(input);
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
            String substring = input.substring(start, end + 1);

            return substring;
        }
        throw new IllegalArgumentException("No valid JSON object found in input: \n %s".formatted(input));
    }

    public static String sanitizeJsonString(String json) {
        return json
            .replace("\\'", "'")
            .replaceAll("\\\\(?!n)", "");
    }

}