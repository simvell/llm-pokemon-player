package com.simvel.pokemon;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.simvel.pokemon.domain.*;
import dev.langchain4j.data.message.*;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.vertexai.VertexAiGeminiChatModel;
import org.jetbrains.annotations.NotNull;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;
import java.util.*;
import java.util.stream.Stream;

public class PlayingAgent3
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

    public static void main(String[] args) throws JsonProcessingException
    {
        ChatLanguageModel model = VertexAiGeminiChatModel.builder()
            .project(PROJECT_ID)
            .location(LOCATION)
            .modelName(MODEL_ID_THINKING)
            .maxOutputTokens(8192)
            .build();

        WorldModel2 worldModel = new WorldModel2();
        String oldAction = "";

        while (true)
        {
            delay(4_000);
            List<ImageContent> img = getImageContents(VisionType.GRID);
            System.out.println("Screenshot taken");

            boolean planningRound = executionRounds.isEmpty() || executionRounds.getLast().descriptions().size() > 8;
            List<String> observedImages = img.subList(1, img.size()).stream().map(imageContent -> imageContent.image().base64Data()).toList();
            List<WorldModel2.Tile> observedGrid = LPIPSClient.sendRequests(observedImages, worldModel.getTiles().values().stream().toList());

            Optional<String> jsonResVision = askModel(model, img.subList(0,1), PromptBuilder.createPrompt(PromptType.SEE, VisionType.SINGLE, executionRounds, null, null, observedGrid));
            if (extracted(jsonResVision)) continue;
            VisionResponse2 visionResponse = new ObjectMapper().readValue(jsonResVision.get(), VisionResponse2.class);
            List<List<String>> currentView = worldModel.updateWorld(oldAction, visionResponse, observedGrid);
            System.out.println(worldModel.querySurroundings(4));
            System.out.println(currentView);
            //System.out.println(worldModel.querySurroundingsConfidence(4));
            //System.out.println(worldModel.querySurroundingsWalkable(4));

            Optional<String> jsonRes;
            if (planningRound)
            {
                jsonRes = askModel(model, img.subList(0, 1), PromptBuilder.createPrompt(PromptType.PLAN, VisionType.SINGLE, executionRounds, data, worldModel, null));
                if (extracted(jsonRes)) continue;
                PlannerResponse plannerResponse = new ObjectMapper().readValue(jsonRes.get(), PlannerResponse.class);

                data.put("knowledge", plannerResponse.knowledge().toString());
                data.put("plan", plannerResponse.plan().toString());
                int executionRoundNumber = executionRounds.isEmpty() ? 0 : executionRounds.getLast().i();
                executionRounds.add(new ExecutionRound(executionRoundNumber + 1, plannerResponse.policy(), new ArrayList<>()));
            }
            else
            {
                // Act based on world model and policy
                jsonRes = askModel(model, List.of(), PromptBuilder.createPrompt(PromptType.ACT, VisionType.SINGLE, executionRounds, null, worldModel, observedGrid));
                if (extracted(jsonRes)) continue;
                ExecutorResponse executorResponse = new ObjectMapper().readValue(jsonRes.get(), ExecutorResponse.class);

                oldAction = executorResponse.action();

                //performAction(oldAction);
                executionRounds.getLast().descriptions().add(executorResponse.description().toString() + "\n" +  visionResponse);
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

    @NotNull
    private static List<ImageContent> getImageContents(VisionType visionType)
    {
        List<Rectangle> rectangles = new ArrayList<>();
        List<ImageContent> images = new ArrayList<>();
        int unit = 96;
        int yOffset = 160;

        Rectangle fullRectangle = new Rectangle(0, yOffset, unit * 10, unit * 9);
        switch (visionType)
        {
            case SINGLE ->
            {
                rectangles.add(fullRectangle);
            }
            case MAGNIFIED ->
            {
                rectangles.add(fullRectangle);
                rectangles.add(new Rectangle(245, 415, 285, 290));
            }
            case GRID ->
            {
                rectangles.add(fullRectangle);
                for (int i = 0; i < unit * 10; i += unit)
                {
                    for (int j = yOffset; j < yOffset + unit * 9; j += unit)
                    {
                        rectangles.add(new Rectangle(i, j, unit - 1, unit - 1));
                    }
                }
            }
        }

        for (Rectangle rectangle : rectangles)
        {
            ScreenCapture screenCapture = new ScreenCapture(rectangle);
            String base64Data;
            try
            {
                String name = "pic" + (int) rectangle.getX() + "_" + (int) rectangle.getY() + "_" + rectangle.height;
                base64Data = screenCapture.captureScreen(name, unit);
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

            return input.substring(start, end + 1);
        }
        throw new IllegalArgumentException("No valid JSON object found in input: \n %s".formatted(input));
    }

    public static String sanitizeJsonString(String json) {
        return json
            .replace("\\'", "'")
            .replaceAll("\\\\(?!n)", "");
    }

}