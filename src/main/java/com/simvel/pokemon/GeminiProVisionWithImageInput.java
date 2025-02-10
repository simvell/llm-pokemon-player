package com.simvel.pokemon;

import dev.langchain4j.data.message.*;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.vertexai.VertexAiGeminiChatModel;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;

public class GeminiProVisionWithImageInput
{
    // gcloud init
    // gcloud auth application-default login
    private static final String LOCATION = "us-central1";
    private static final String MODEL_ID = "gemini-2.0-flash-001";
    private static final String PROJECT_ID = "shining-sol-450516-g4";

    public static void main(String[] args) throws Exception
    {
        Rectangle rectangle = new Rectangle(0, 200, 500, 800);
        ScreenCapture screenCapture = new ScreenCapture(rectangle);
        String base64Data = screenCapture.captureScreen();

        ChatLanguageModel visionModel = VertexAiGeminiChatModel.builder()
            .project(PROJECT_ID)
            .location(LOCATION)
            .modelName(MODEL_ID)
            .build();

        ChatMessage from = UserMessage.from(
            ImageContent.from(base64Data, "image/png"),
            TextContent.from("What do you see?")
        );

        ChatResponse response = visionModel.chat(from);
        
        System.out.println(response.aiMessage().text());
    }
}