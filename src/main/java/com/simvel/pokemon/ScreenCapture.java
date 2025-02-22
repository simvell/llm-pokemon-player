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

    public String captureScreen(String name, int unit) throws AWTException
    {
        Robot robot = new Robot();
        BufferedImage screenCapture = robot.createScreenCapture(captureArea);

        if (captureArea.height < 100)
        {
            int targetWidth = 32;
            int targetHeight = 32;
            BufferedImage scaledImage48 = new BufferedImage(targetWidth, targetHeight, screenCapture.getType());
            Graphics2D g2d48 = scaledImage48.createGraphics();
            g2d48.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2d48.drawImage(screenCapture, 0, 0, targetWidth, targetHeight, null);
            g2d48.dispose();
            screenCapture = scaledImage48;
        }
        else
        {
            screenCapture = addGridLines(screenCapture, unit, unit, Color.RED);
        }
        try
        {
            saveCapture(screenCapture, name + ".png");
        } catch (Exception e)
        {
            throw new RuntimeException(e);
        }
        return convertBufferedImageToBase64(screenCapture);
    }

    public static BufferedImage addGridLines(BufferedImage image, int tileWidth, int tileHeight, Color gridColor) {
        if (image == null) {
            return null; // Or throw an exception if you prefer
        }

        Graphics2D g2d = image.createGraphics();
        if (g2d == null) {
            return image; // Or handle the error appropriately
        }

        try {
            g2d.setColor(gridColor);
            g2d.setStroke(new BasicStroke(1)); // Set grid line thickness (1 pixel in this case)

            // Draw vertical grid lines
            for (int x = tileWidth; x < image.getWidth(); x += tileWidth) {
                g2d.drawLine(x, 0, x, image.getHeight());
            }

            // Draw horizontal grid lines
            for (int y = tileHeight; y < image.getHeight(); y += tileHeight) {
                g2d.drawLine(0, y, image.getWidth(), y);
            }

        } finally {
            g2d.dispose(); // Dispose of the Graphics2D object to release resources
        }

        return image;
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