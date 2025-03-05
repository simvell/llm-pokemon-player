package com.simvel.pokemon;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.json.JsonReadFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.simvel.pokemon.domain.*;
import dev.langchain4j.data.message.*;
import dev.langchain4j.model.anthropic.AnthropicChatModel;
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
import java.util.concurrent.*;
import java.util.stream.Stream;

public class PlayingAgent3
{
    // gcloud init
    // gcloud auth application-default login
    // uvicorn embed5:app --workers 12 --host 0.0.0.0 --port 8000
    private static final String LOCATION = "us-central1";
    private static final String PROJECT_ID = "shining-sol-450516-g4";
    //private static final String LOCATION2 = "europe-west1";
    //private static final String MODEL_ID = "claude-3-7-sonnet@20250219";
    private static final String MODEL_ID = "gemini-2.0-pro-exp-02-05";
    private static final LinkedList<StoryElement> story = new LinkedList<>();
    private static final Map<Integer, Integer> tileCache = new HashMap<>();
    private static final Map<Integer, Tile2> canonicalTile = new HashMap<>();
    private static ChatLanguageModel chatModel = VertexAiGeminiChatModel.builder()
        .project(PROJECT_ID)
        .location(LOCATION)
        .modelName(MODEL_ID)
        .maxOutputTokens(8192)
        .build();

    private static ChatLanguageModel chatModel2 = AnthropicChatModel.builder()
        .modelName("claude-3-7-sonnet-20250219")
        .apiKey(System.getenv("CLAUDE_API_KEY"))
        .build();

    public static void main(String[] args) throws JsonProcessingException
    {
        JsonFactory factory = JsonFactory.builder()
            .enable(JsonReadFeature.ALLOW_TRAILING_COMMA)
            .enable(JsonReadFeature.ALLOW_SINGLE_QUOTES)
            .build();
        ObjectMapper objectMapper = new ObjectMapper(factory);

        for (int round = 0; round < Integer.MAX_VALUE; round++)
        {

            if (round % 10 == 0 && round > 0)
            {
                int startRound = story.stream().filter(storyElement -> storyElement instanceof Round).map(storyElement -> ((Round) storyElement).i()).min(Comparator.comparing(Integer::intValue)).orElseThrow();
                int endRound = story.stream().filter(storyElement -> storyElement instanceof Round).map(storyElement -> ((Round) storyElement).i()).max(Comparator.comparing(Integer::intValue)).orElseThrow();
                int lastChapterIndex = story.stream().filter(storyElement -> storyElement instanceof Chapter).map(storyElement -> ((Chapter) storyElement).chapterIndex()).max(Comparator.comparing(Integer::intValue)).orElse(0);

                Optional<String> jsonResSleep = askModel(chatModel, List.of(), PromptBuilder2.sleepPrompt(story, startRound, endRound));
                if (extracted(jsonResSleep)) continue;
                SleepResponse sleepResponse = objectMapper.readValue(jsonResSleep.get(), SleepResponse.class);

                List<StoryElement> rounds = story.stream().filter(storyElement -> storyElement instanceof Round).toList();
                story.removeAll(rounds);
                story.addLast(new Chapter(lastChapterIndex + 1, startRound, endRound, sleepResponse.toString()));
            }

            if (story.stream().filter(storyElement -> storyElement instanceof Chapter).count() > 10)
            {
                int startChapter = story.stream().filter(storyElement -> storyElement instanceof Chapter).map(storyElement -> ((Chapter) storyElement).chapterIndex()).min(Comparator.comparing(Integer::intValue)).orElseThrow();
                int endChapter = story.stream().filter(storyElement -> storyElement instanceof Chapter).map(storyElement -> ((Chapter) storyElement).chapterIndex()).max(Comparator.comparing(Integer::intValue)).orElseThrow();
                int lastEpisodeIndex = story.stream().filter(storyElement -> storyElement instanceof Episode).map(storyElement -> ((Episode) storyElement).episodeIndex()).max(Comparator.comparing(Integer::intValue)).orElse(0);

                Optional<String> jsonResSleep = askModel(chatModel, List.of(), PromptBuilder2.deepSleepPrompt(story, startChapter, endChapter));
                if (extracted(jsonResSleep)) continue;
                SleepResponse sleepResponse = objectMapper.readValue(jsonResSleep.get(), SleepResponse.class);

                List<StoryElement> rounds = story.stream().filter(storyElement -> storyElement instanceof Round).toList();
                story.removeAll(rounds);
                story.addLast(new Chapter(lastEpisodeIndex + 1, startChapter, endChapter, sleepResponse.toString()));
            }

            List<ImageContent> img = getImageContents(VisionType.GRID);
            String observedGridClean = rawTokenGrid(img.subList(1, img.size()));

            Optional<String> jsonResVision = askModel(chatModel, img.subList(0, 1), PromptBuilder2.visionPrompt(observedGridClean));
            if (extracted(jsonResVision)) continue;
            VisionResponse2 visionResponse = objectMapper.readValue(jsonResVision.get(), VisionResponse2.class);

            VisionResponse2 updatedVisionResponse = getVisionResponse2(visionResponse);
            System.out.println(updatedVisionResponse);

            delay(5_000);

            Optional<String> jsonRes = askModel(chatModel, List.of(), PromptBuilder2.actPrompt(story, "", observedGridClean + "\n" + updatedVisionResponse));
            if (extracted(jsonRes)) continue;
            ExecutorResponse2 executorResponse = objectMapper.readValue(jsonRes.get(), ExecutorResponse2.class);

            List<String> performedActions = new ArrayList<>();
            for (String action : executorResponse.actions())
            {
                performAction(action);
                performedActions.add(action);
            }

            story.add(new Round(round, new GameState(""), "Token grid:\n" + observedGridClean + "\n" + updatedVisionResponse, performedActions, executorResponse.motivation()));
            logStoryToFile(story.toString());
        }
    }

    @NotNull
    private static VisionResponse2 getVisionResponse2(VisionResponse2 visionResponse)
    {
        HashMap<String, String> newKeys = new HashMap<>();
        if (visionResponse.keys() != null)
        {

            visionResponse.keys().forEach((tileId, description) ->
            {

                Optional<Tile2> tile21 = canonicalTile.values().stream()
                    .filter(tile2 -> tile2.getId().equals(tileId))
                    .findFirst();
                if (tile21.isEmpty())
                {
                    System.out.println("WARN " + tileId + " has no canonical tile");
                    newKeys.put(tileId, "Unknown");
                }
                else
                {
                    tile21.get().updateRecentDescriptions(description);
                    newKeys.put(tileId, tile21.get().getBestDescription());
                }
            });
        }
        return new VisionResponse2(newKeys, visionResponse.description());
    }

    @NotNull
    private static String rawTokenGrid(List<ImageContent> img)
    {
        List<String> observedImages = img.stream().map(imageContent -> imageContent.image().base64Data()).toList();
        List<Tile2> observedGrid = LPIPSClient.sendRequests(observedImages, canonicalTile, tileCache);
        String observedGridClean = formatTileGrid(observedGrid);
        System.out.println(observedGridClean);
        return observedGridClean;
    }

    private static boolean extracted(Optional<String> jsonRes)
    {
        if (jsonRes.isEmpty())
        {
            System.out.println("Failed to talk to model");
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

    public static String formatTileGrid(List<Tile2> tiles) {
        if (tiles.isEmpty()) return "";

        int numRows = 9; // Assuming a fixed number of rows
        int numCols = (int) Math.ceil(tiles.size() / (double) numRows);
        StringBuilder grid = new StringBuilder();

        for (int row = 0; row < numRows; row++) {
            for (int col = 0; col < numCols; col++) {
                int index = col * numRows + row;
                if (index < tiles.size()) {
                    grid.append(tiles.get(index).getId()).append(" ");
                }
            }
            grid.append("\n");
        }

        return grid.toString().trim();
    }

    @NotNull
    private static Optional<String> askModel(ChatLanguageModel model, List<ImageContent> img, String prompt)
    {
        TextContent txt = TextContent.from(prompt);
        List<Content> contents = Stream.concat(Stream.of(txt), img.stream()).toList();
        ChatMessage userMessage = UserMessage.from(contents);
        ExecutorService executor = Executors.newSingleThreadExecutor();
        Future<String> future = executor.submit(() -> {
            ChatResponse chat = model.chat(userMessage);
            System.out.println(chat.aiMessage().text());
            String jsonRes = extractJson(chat.aiMessage().text());
            logToFile(txt.text(), jsonRes);
            System.out.println(jsonRes);
            return jsonRes;
        });

        try {
            String result = future.get(10, TimeUnit.SECONDS); // Set timeout here
            return Optional.ofNullable(result);
        } catch (TimeoutException e) {
            System.err.println("Timeout! Model took too long.");
            future.cancel(true);
            return Optional.empty();
        } catch (Exception e) {
            System.err.println(e);
            return Optional.empty();
        } finally {
            executor.shutdown();
        }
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
            case CONVOLUTIONS ->
            {
                rectangles.add(fullRectangle);
                for (int i = 0; i < unit * 8; i += unit)
                {
                    for (int j = yOffset; j < yOffset + unit * 7; j += unit)
                    {
                        rectangles.add(new Rectangle(i, j, 3 * unit - 1, 3 * unit - 1));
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
                delay(2_000);
                System.out.println("Performed action: " + action);
            }
        } catch (AWTException e) {
            e.printStackTrace();
        }
    }

    private static void logStoryToFile(String story) {
        try (PrintWriter out = new PrintWriter(new FileWriter("story.txt", false))) {
            out.println(story);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static void logToFile(String prompt, String response) {
        try (PrintWriter out = new PrintWriter(new FileWriter("log.txt", false))) {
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
        //input = sanitizeJson(input);
        //input = sanitizeJsonString(input);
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
    public static String sanitizeJson(String json)
    {
        return json.replaceAll("(?<!\\\\)\"", "\\\\\"") // Escape unescaped quotes
            .replace("\\\\\"", "\""); // Prevent double escaping
    }

}