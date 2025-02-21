package com.simvel.pokemon;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Base64;
import javax.imageio.ImageIO;

public class ImageDiff {
    private static BufferedImage decodeBase64ToImage(String base64) {
        // Remove data URL prefix if present.
        if (base64.contains(",")) {
            base64 = base64.split(",")[1];
        }
        byte[] imageBytes = Base64.getDecoder().decode(base64);
        try (ByteArrayInputStream bis = new ByteArrayInputStream(imageBytes)) {
            try
            {
                return ImageIO.read(bis);
            } catch (IOException e)
            {
                throw new RuntimeException(e);
            }
        } catch (IOException e)
        {
            throw new RuntimeException(e);
        }
    }

    public static boolean hasMoved(String img1in, String img2in) {
        BufferedImage img1 = decodeBase64ToImage(img1in);
        BufferedImage img2 = decodeBase64ToImage(img2in);
        int width = Math.max(img1.getWidth(), img2.getWidth());
        int height = Math.max(img1.getHeight(), img2.getHeight());
        BufferedImage difference = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);

        int total = 0;
        int diff = 0;

        // Loop over each pixel
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                total++;
                int rgb1 = (x < img1.getWidth() && y < img1.getHeight()) ? img1.getRGB(x, y) : 0;
                int rgb2 = (x < img2.getWidth() && y < img2.getHeight()) ? img2.getRGB(x, y) : 0;
                
                if (rgb1 == rgb2) {
                    // No difference, copy original (or set transparent)
                    difference.setRGB(x, y, new Color(0, 0, 0, 0).getRGB());
                } else {
                    // Mark difference with a color (e.g., red)
                    difference.setRGB(x, y, Color.RED.getRGB());
                    diff++;
                }
            }
        }
        return ((double) diff / total) > 0.1;
    }
}
