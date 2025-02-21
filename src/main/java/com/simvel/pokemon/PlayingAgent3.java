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
        delay(4_000);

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
            List<ImageContent> img = getImageContents(VisionType.GRID);

            boolean planningRound = executionRounds.isEmpty() || executionRounds.getLast().descriptions().size() > 8;

            Optional<String> jsonResVision;
            Optional<String> jsonRes;
            if (planningRound)
            {
                jsonRes = askModel(model, img.subList(0, 1), PromptBuilder.createPrompt(PromptType.PLAN, VisionType.SINGLE, executionRounds, data, worldModel));
                if (extracted(jsonRes)) continue;
                PlannerResponse plannerResponse = new ObjectMapper().readValue(jsonRes.get(), PlannerResponse.class);

                data.put("knowledge", plannerResponse.knowledge().toString());
                data.put("plan", plannerResponse.plan().toString());
                int executionRoundNumber = executionRounds.isEmpty() ? 0 : executionRounds.getLast().i();
                executionRounds.add(new ExecutionRound(executionRoundNumber + 1, plannerResponse.policy(), new ArrayList<>()));
            }
            else
            {
                // See
                jsonResVision = askModel(model, img.subList(0,1), PromptBuilder.createPrompt(PromptType.SEE, VisionType.SINGLE, executionRounds, null, worldModel));
                if (extracted(jsonResVision)) continue;
                VisionResponse2 visionResponse = new ObjectMapper().readValue(jsonResVision.get(), VisionResponse2.class);

                // Problem is that tiles may sometimes be overlaid by characters. So we need to world model to consider movable tiles, who belong to a region rather than coordinate?
                // We have one grid of known label patterns and one of current label patterns. Our job is to figure out our offset in the canon grid, and figure out our movement from that. Or, if ported, we set movement as ported
                // I guess we should keep feeding the observations into the world model, which makes our observations more intelligent, but acting should mainly be based on observation

                List<List<String>> observedGrid = getObservedGrid(img.subList(1, img.size()), worldModel);

                List<List<String>> currentView = worldModel.updateWorld(oldAction, visionResponse, observedGrid);

                // Log world model
                System.out.println(worldModel.querySurroundings(4));
                System.out.println(currentView);
                //System.out.println(worldModel.querySurroundingsConfidence(4));
                //System.out.println(worldModel.querySurroundingsWalkable(4));

                // Act based on world model and policy
                jsonRes = askModel(model, List.of(), PromptBuilder.createPrompt(PromptType.ACT, VisionType.SINGLE, executionRounds, null, worldModel));
                if (extracted(jsonRes)) continue;
                ExecutorResponse executorResponse = new ObjectMapper().readValue(jsonRes.get(), ExecutorResponse.class);

                oldAction = executorResponse.action();

                //performAction(oldAction);
                executionRounds.getLast().descriptions().add(executorResponse.description().toString() + "\n" +  visionResponse);
            }

            delay(1_000);
        }
    }

    @NotNull
    private static List<List<String>> getObservedGrid(List<ImageContent> img, WorldModel2 worldModel)
    {
        // uvicorn embed5:app --workers 12 --host 0.0.0.0 --port 8000
        List<List<String>> observedGrid = new ArrayList<>();
        List<String> newTiles = new ArrayList<>();
        int row;
        for (int i = 0; i < 90; i++)
        {
            if (i < 9)
            {
                observedGrid.add(new ArrayList<>());
            }
            row = i % 9;
            String base64Img = img.get(i).image().base64Data();
            String associatedTile = worldModel.findAssociatedTile(base64Img);
            if (associatedTile.length() > 100)
            {
                double topSimilarity = 0;
                String associatedNewTile = base64Img;
                for (String newTile : newTiles)
                {
                    double similarity = ImageSimilarity.similarityBase64(base64Img, newTile);
                    if (similarity > topSimilarity)
                    {
                        topSimilarity = similarity;
                        associatedNewTile = newTile;
                    }
                }
                if (topSimilarity >= 0.95)
                {
                    associatedTile = associatedNewTile;
                }
                else
                {
                    newTiles.add(associatedTile);
                }
            }
            observedGrid.get(row).add(associatedTile);
        }
        System.out.println("New tiles: " + newTiles.size());
        return observedGrid;
    }

    @NotNull
    private static List<List<String>> getObservedGrid2(List<ImageContent> img, WorldModel2 worldModel)
    {
        // uvicorn embed5:app --workers 12 --host 0.0.0.0 --port 8000
        List<List<String>> observedGrid = new ArrayList<>();
        List<String> newTiles = new ArrayList<>();
        int row;
        for (int i = 0; i < 90; i++)
        {
            if (i < 9)
            {
                observedGrid.add(new ArrayList<>());
            }
            row = i % 9;
            String base64Img = img.get(i).image().base64Data();
            String associatedTile = worldModel.findAssociatedTile(base64Img);
            if (associatedTile.length() > 100)
            {
                double topSimilarity = 0;
                String associatedNewTile = base64Img;
                for (String newTile : newTiles)
                {
                    //double similarity = LPIPSClient.sendRequests(base64Img, newTile);
                    double similarity = 0.0;
                    if (similarity > topSimilarity)
                    {
                        topSimilarity = similarity;
                        associatedNewTile = newTile;
                    }
                }
                if (topSimilarity >= 0.95)
                {
                    associatedTile = associatedNewTile;
                }
                else
                {
                    newTiles.add(associatedTile);
                }
            }
            observedGrid.get(row).add(associatedTile);
        }
        System.out.println("New tiles: " + newTiles.size());
        return observedGrid;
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

        Rectangle fullRectangle = new Rectangle(0, 195, 850, 765);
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
                for (int i = 0; i < 850; i += 85)
                {
                    for (int j = 195; j < 195 + 765; j += 85)
                    {
                        rectangles.add(new Rectangle(i, j, 85, 85));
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
                base64Data = screenCapture.captureScreen("pic" + (int) rectangle.getX() + "_" + (int) rectangle.getY());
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