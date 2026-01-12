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

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.List;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Stream;

public class PlayingAgent4
{
    // gcloud init
    // gcloud auth application-default login
    // uvicorn embed5:app --workers 12 --host 0.0.0.0 --port 8000
    private static final String LOCATION = "us-central1";
    private static final String PROJECT_ID = "shining-sol-450516-g4";
    //private static final String LOCATION2 = "europe-west1";
    //private static final String MODEL_ID = "claude-3-7-sonnet@20250219";
    //private static final String MODEL_ID = "gemini-2.0-pro-exp-02-05";
    private static final String MODEL_ID = "gemini-2.5-pro-preview-03-25";
    private static final LinkedList<StoryElement> story = new LinkedList<>();
    private static final Map<Integer, Integer> tileCache = new HashMap<>();
    private static final Map<Integer, Tile2> canonicalTile = new HashMap<>();
    private static PyBoyClient client = new PyBoyClient("http://127.0.0.1:5000");
    private static ChatLanguageModel chatModel = VertexAiGeminiChatModel.builder()
        .project(PROJECT_ID)
        .location(LOCATION)
        .modelName(MODEL_ID)
        .maxOutputTokens(8192)
        .build();
    private static final JsonFactory factory = JsonFactory.builder()
        .enable(JsonReadFeature.ALLOW_TRAILING_COMMA)
        .enable(JsonReadFeature.ALLOW_SINGLE_QUOTES)
        .enable(JsonReadFeature.ALLOW_UNESCAPED_CONTROL_CHARS)
        .build();
    public static final ObjectMapper objectMapper = new ObjectMapper(factory);

    private static ChatLanguageModel chatModel2 = AnthropicChatModel.builder()
        .modelName("claude-3-7-sonnet-20250219")
        .apiKey(System.getenv("CLAUDE_API_KEY"))
        .build();

    public static void main(String[] args) throws IOException, InterruptedException
    {
        for (int round = 0; round < Integer.MAX_VALUE; round++)
        {
            GameState gameState = client.gameState();
            System.out.println("round " + round + " " + gameState);
            delay(3_000);

            if (story.stream().filter(storyElement -> storyElement instanceof Round).count() >= 10)
            {
                int startRound = story.stream().filter(storyElement -> storyElement instanceof Round).map(storyElement -> ((Round) storyElement).i()).min(Comparator.comparing(Integer::intValue)).orElseThrow();
                int endRound = story.stream().filter(storyElement -> storyElement instanceof Round).map(storyElement -> ((Round) storyElement).i()).max(Comparator.comparing(Integer::intValue)).orElseThrow();
                int lastChapterIndex = story.stream().filter(storyElement -> storyElement instanceof Chapter).map(storyElement -> ((Chapter) storyElement).chapterIndex()).max(Comparator.comparing(Integer::intValue)).orElse(0);

                Optional<String> jsonResSleep = askModel(chatModel, List.of(), PromptBuilder2.sleepPrompt(story, startRound, endRound));
                if (extracted(jsonResSleep)) continue;
                Optional<SleepResponse> sleepResponse = (Optional<SleepResponse>) parseToClass(jsonResSleep, SleepResponse.class);
                if (sleepResponse.isEmpty())
                {
                    round--;
                    continue;
                }

                List<StoryElement> rounds = story.stream().filter(storyElement -> storyElement instanceof Round).toList();
                story.removeAll(rounds);
                story.addLast(new Chapter(lastChapterIndex + 1, startRound, endRound, sleepResponse.get().toString()));
            }

            if (story.stream().filter(storyElement -> storyElement instanceof Chapter).count() >= 10)
            {
                int startChapter = story.stream().filter(storyElement -> storyElement instanceof Chapter).map(storyElement -> ((Chapter) storyElement).chapterIndex()).min(Comparator.comparing(Integer::intValue)).orElseThrow();
                int endChapter = story.stream().filter(storyElement -> storyElement instanceof Chapter).map(storyElement -> ((Chapter) storyElement).chapterIndex()).max(Comparator.comparing(Integer::intValue)).orElseThrow();
                int lastEpisodeIndex = story.stream().filter(storyElement -> storyElement instanceof Episode).map(storyElement -> ((Episode) storyElement).episodeIndex()).max(Comparator.comparing(Integer::intValue)).orElse(0);

                Optional<String> jsonResSleep = askModel(chatModel, List.of(), PromptBuilder2.deepSleepPrompt(story, startChapter, endChapter));
                if (extracted(jsonResSleep)) continue;
                Optional<SleepResponse> sleepResponse = (Optional<SleepResponse>) parseToClass(jsonResSleep, SleepResponse.class);
                if (sleepResponse.isEmpty())
                {
                    round--;
                    continue;
                }

                List<StoryElement> rounds = story.stream().filter(storyElement -> storyElement instanceof Chapter).toList();
                story.removeAll(rounds);
                story.addLast(new Episode(lastEpisodeIndex + 1, startChapter, endChapter, sleepResponse.get().toString()));
            }
            List<String> img = getImageContents();
            List<String> observedGridClean = rawTokenGrid(img.subList(1, img.size()), gameState.playerPosition());

            Optional<String> jsonResVision = askModel(chatModel, img.subList(0, 1), PromptBuilder2.visionPrompt(observedGridClean.getFirst()));
            if (extracted(jsonResVision)) continue;
            Optional<VisionResponse2> visionResponse = (Optional<VisionResponse2>) parseToClass(jsonResVision, VisionResponse2.class);
            if (visionResponse.isEmpty())
            {
                round--;
                continue;
            }

            VisionResponse2 updatedVisionResponse = getVisionResponse2(visionResponse.get());

            delay(5_000);

            String tokenGridAndKeysAndDescription = updatedVisionResponse.description() == null ? "Token grid:\n" + observedGridClean.getLast() + "\n" + updatedVisionResponse : "Not in overworld. Description of view:" + updatedVisionResponse.description();
            Optional<String> jsonRes = askModel(chatModel, List.of(), PromptBuilder2.actPrompt(story, gameState, tokenGridAndKeysAndDescription));
            if (extracted(jsonRes)) continue;
            Optional<ExecutorResponse2> executorResponse = (Optional<ExecutorResponse2>) parseToClass(jsonRes, ExecutorResponse2.class);
            if (executorResponse.isEmpty())
            {
                round--;
                continue;
            }

            Set<String> validActions = Set.of("a", "b", "up", "down", "left", "right", "start", "select");
            List<String> performedActions = new ArrayList<>();
            for (String action : executorResponse.get().actions())
            {
                if (validActions.stream().anyMatch(validAction -> validAction.equalsIgnoreCase(action)))
                {
                    performAction(action);
                    performedActions.add(action);
                }
                else
                {
                    System.out.println("Invalid action");
                }
            }

            story.add(new Round(round, gameState, updatedVisionResponse.description() != null ? updatedVisionResponse.description() : "none", performedActions, executorResponse.get().motivation()));
            logStoryToFile(story.toString());
        }
    }

    private static Optional<?> parseToClass(Optional<String> jsonResVision, Class<?> hello)
    {
        try
        {
            return Optional.ofNullable(objectMapper.readValue(jsonResVision.get(), hello));
        } catch (JsonProcessingException e)
        {
            return Optional.empty();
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
    private static List<String> rawTokenGrid(List<String> img, PlayerPosition playerPosition)
    {
        List<String> observedImages = img.stream().toList();
        List<Tile2> observedGrid = LPIPSClient.sendRequests(observedImages, canonicalTile, tileCache);
        String observedGridClean = formatTileGrid(observedGrid, playerPosition,false, 0);
        String observedGridCleanCoordinates = formatTileGrid(observedGrid, playerPosition, true, 0);
        System.out.println(observedGridCleanCoordinates);
        return List.of(observedGridClean, observedGridCleanCoordinates);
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

    public static String formatTileGrid(List<Tile2> tiles, PlayerPosition playerPosition, boolean coordinates, int zoom) {
        if (tiles.isEmpty()) return "";

        int numRows = 9; // Assuming a fixed number of rows
        int numCols = (int) Math.ceil(tiles.size() / (double) numRows);
        StringBuilder grid = new StringBuilder();

        for (int row = zoom; row < numRows - zoom; row++) {
            for (int col = zoom; col < numCols - zoom; col++) {
                int index = row * numCols + col;
                if (index < tiles.size())
                {
                    StringBuilder coord = new StringBuilder().append("(").append((col - 4) + playerPosition.x()).append(",").append(playerPosition.y() - 4 + row).append(") ");
                    if (coordinates)
                    {
                        grid.append(coord);
                    }
                    grid.append(tiles.get(index).getId()).append(" ");
                }
            }
            grid.append("\n");
        }

        return grid.toString().trim();
    }

    @NotNull
    private static Optional<String> askModel(ChatLanguageModel model, List<String> img, String prompt)
    {
        TextContent txt = TextContent.from(prompt);
        List<Content> contents = Stream.concat(Stream.of(txt), img.stream().map(s -> ImageContent.from(s, "image/png", ImageContent.DetailLevel.HIGH))).toList();
        ChatMessage userMessage = UserMessage.from(contents);
        ExecutorService executor = Executors.newSingleThreadExecutor();
        Future<String> future = executor.submit(() -> {
            ChatResponse chat = model.chat(userMessage);
            System.out.println(chat.aiMessage().text());
            String jsonRes = extractJson(chat.aiMessage().text());
            logToFile(txt.text(), jsonRes);
            return jsonRes;
        });

        try {
            String result = future.get(15, TimeUnit.SECONDS); // Set timeout here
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

    public static List<String> splitImageIntoTiles(String base64String) throws IOException
    {
        // Decode the base64 string to bytes
        byte[] decodedBytes = Base64.getDecoder().decode(base64String);

        // Create a BufferedImage from the decoded bytes
        BufferedImage originalImage;
        try (ByteArrayInputStream bais = new ByteArrayInputStream(decodedBytes))
        {
            originalImage = ImageIO.read(bais);
        }

        int fullWidth = originalImage.getWidth();
        int fullHeight = originalImage.getHeight();

        // Calculate each tile's width and height
        // (image must be 10 tiles across, 9 tiles down, each tile is a square)
        int tileWidth = fullWidth / 10;   // for 10 columns
        int tileHeight = fullHeight / 9;  // for 9 rows

        List<String> tiles = new ArrayList<>(90);

        // Extract sub-images (10 across, 9 down)
        for (int row = 0; row < 9; row++)
        {
            for (int col = 0; col < 10; col++)
            {
                BufferedImage subImage = originalImage.getSubimage(
                    col * tileWidth,
                    row * tileHeight,
                    tileWidth,
                    tileHeight
                );

                // Convert the sub-image back to base64
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                ImageIO.write(subImage, "png", baos);
                String tileBase64 = Base64.getEncoder().encodeToString(baos.toByteArray());

                tiles.add(tileBase64);
            }
        }

        return tiles;
    }


    @NotNull
    private static List<String> getImageContents()
    {
        ArrayList<String> images = new ArrayList<>();
        try
        {
            String screenshot = client.getScreenshot();
            List<String> strings = splitImageIntoTiles(screenshot);
            String gridified = addRedGridToBase64Image(screenshot);
            images.add(gridified);
            images.addAll(strings);
        } catch (IOException | InterruptedException e)
        {
            throw new RuntimeException(e);
        } catch (Exception e)
        {
            throw new RuntimeException(e);
        }

        return images;
    }

    public static String addRedGridToBase64Image(String base64Png) throws Exception {
        byte[] imageBytes = Base64.getDecoder().decode(base64Png);
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(imageBytes));

        int width = image.getWidth();
        int height = image.getHeight();

        Graphics2D graphics = image.createGraphics();
        graphics.setColor(Color.RED);
        graphics.setStroke(new BasicStroke(2)); // thickness of grid lines

        // Draw vertical lines (9 lines for 10 columns)
        for (int i = 1; i < 10; i++) {
            int x = i * width / 10;
            graphics.drawLine(x, 0, x, height);
        }

        // Draw horizontal lines (8 lines for 9 rows)
        for (int i = 1; i < 9; i++) {
            int y = i * height / 9;
            graphics.drawLine(0, y, width, y);
        }

        graphics.dispose();

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(image, "png", baos);

        return Base64.getEncoder().encodeToString(baos.toByteArray());
    }

    private static void performAction(String action) {
        try {
            client.pressButton(action);
            System.out.println("Performed action: " + action);
            delay(2_000);
        } catch (IOException | InterruptedException e)
        {
            throw new RuntimeException(e);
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