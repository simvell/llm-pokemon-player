package com.simvel.pokemon;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.simvel.pokemon.domain.PromptType;
import com.simvel.pokemon.domain.VisionResponse2;
import com.simvel.pokemon.domain.VisionType;
import dev.langchain4j.data.message.*;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.vertexai.VertexAiGeminiChatModel;
import org.jetbrains.annotations.NotNull;

import java.awt.*;
import java.util.List;
import java.util.*;
import java.util.stream.Stream;

public class VisionSuperposition
{
    // gcloud init
    // gcloud auth application-default login
    private static final String LOCATION = "us-central1";
    private static final String MODEL_ID_THINKING = "gemini-2.0-pro-exp-02-05";
    private static final String PROJECT_ID = "shining-sol-450516-g4";

    public static void main(String[] args) throws JsonProcessingException
    {
        delay(4_000);
        VisionType visionType = VisionType.GRID;

        ChatLanguageModel model = VertexAiGeminiChatModel.builder()
            .project(PROJECT_ID)
            .location(LOCATION)
            .modelName(MODEL_ID_THINKING)
            .maxOutputTokens(8192)
            .build();

        WorldModel worldModel = new WorldModel();
        String olfFullImg = null;

        while (true)
        {
            List<ImageContent> img = getImageContents(visionType);
            Optional<String> jsonResVision;
            jsonResVision = askModel(model, img, PromptBuilder.createPrompt(PromptType.SEE, visionType, List.of(), null, worldModel));
            if (failed(jsonResVision)) continue;
            VisionResponse2 visionResponse = new ObjectMapper().readValue(jsonResVision.get(), VisionResponse2.class);
            //worldModel.updateWorld(visionResponse, true, true, null, false);

            delay(1_000);
        }
    }

    private static boolean failed(Optional<String> jsonRes)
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
        System.out.println(jsonRes);
        return Optional.of(jsonRes);
    }

    @NotNull
    private static List<ImageContent> getImageContents(VisionType visionType)
    {
        List<Rectangle> rectangles = new ArrayList<>();
        List<ImageContent> images = new ArrayList<>();

        switch (visionType)
        {
            case SINGLE -> rectangles.add(new Rectangle(0, 195, 850, 765));
            case MAGNIFIED ->
            {
                rectangles.add(new Rectangle(0, 195, 850, 765));
                rectangles.add(new Rectangle(245, 415, 285, 290));
            }
            case GRID ->
            {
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
                base64Data = screenCapture.captureScreen("pic" + rectangle.getX() + "_" +  rectangle.getY(), 85);
            } catch (AWTException e)
            {
                throw new RuntimeException(e);
            }
            ImageContent img = ImageContent.from(base64Data, "image/png", ImageContent.DetailLevel.HIGH);
            images.add(img);
        }

        return images;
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