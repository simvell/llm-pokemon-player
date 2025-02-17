package com.simvel.pokemon;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.Base64;
import javax.imageio.ImageIO;

public class ScreenCapture
{
    private final Rectangle captureArea;

    public ScreenCapture(Rectangle captureArea)
    {
        this.captureArea = captureArea;
    }

    public String captureScreen(String name) throws AWTException
    {
        Robot robot = new Robot();
        BufferedImage screenCapture = robot.createScreenCapture(captureArea);
        try
        {
            saveCapture(screenCapture, name + ".png");
        } catch (Exception e)
        {
            throw new RuntimeException(e);
        }
        return convertBufferedImageToBase64(screenCapture);
    }

    public void saveCapture(BufferedImage image, String filePath) throws Exception
    {
        ImageIO.write(image, "png", new File(filePath));
    }

    public static String convertBufferedImageToBase64(BufferedImage image) {
        // Use a try-with-resources to ensure the stream is closed automatically
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            // Write the BufferedImage into the ByteArrayOutputStream in PNG format
            ImageIO.write(image, "png", baos);

            // Convert the output stream to a byte array
            byte[] imageBytes = baos.toByteArray();

            // Encode the byte array to a Base64 string
            return Base64.getEncoder().encodeToString(imageBytes);
        } catch (IOException ignored) {
        }
        return null;
    }
}