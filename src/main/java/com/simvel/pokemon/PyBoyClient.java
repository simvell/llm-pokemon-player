package com.simvel.pokemon;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.Base64;
import javax.imageio.ImageIO;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.simvel.pokemon.domain.GameState;
import org.json.JSONObject;

import static com.simvel.pokemon.PlayingAgent4.objectMapper;

public class PyBoyClient {
    private final HttpClient httpClient;
    private final String baseUrl; // e.g. "http://127.0.0.1:5000"

    public PyBoyClient(String baseUrl) {
        this.baseUrl = baseUrl;
        this.httpClient = HttpClient.newHttpClient();
    }

    /**
     * Press a button on the PyBoy emulator.
     *
     * @param button The name of the button to press ("up", "down", "left",
     *               "right", "a", "b", "start", or "select").
     * @throws IOException
     * @throws InterruptedException
     */
    public void pressButton(String button) throws IOException, InterruptedException {
        sendButtonCommand(button, "press");
    }

    /**
     * Release a button on the PyBoy emulator.
     *
     * @param button The name of the button to release ("up", "down", "left",
     *               "right", "a", "b", "start", or "select").
     * @throws IOException
     * @throws InterruptedException
     */
    public void releaseButton(String button) throws IOException, InterruptedException {
        sendButtonCommand(button, "release");
    }

    /**
     * Retrieves the current emulator screen as a BufferedImage.
     *
     * @return A BufferedImage of the current PyBoy screen.
     * @throws IOException
     * @throws InterruptedException
     */
    public String getScreenshot() throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/screenshot"))
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, BodyHandlers.ofString());

        // Make sure we got a 200 OK
        if (response.statusCode() != 200) {
            throw new IOException("Failed to fetch screenshot. Status: " + response.statusCode() 
                                  + ", Body: " + response.body());
        }

        // Parse JSON to extract the Base64 image
        JSONObject json = new JSONObject(response.body());
        String base64Image = json.getString("screenshot");

        return base64Image;
    }

    /**
     * Generic helper method to press or release a button.
     */
    private void sendButtonCommand(String button, String action) throws IOException, InterruptedException {
        // Build JSON payload: e.g. {"button": "a", "action": "press"}
        String requestBody = new JSONObject()
                .put("button", button)
                .put("action", action)
                .toString();

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/button"))
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString(requestBody))
                .build();

        HttpResponse<String> response = httpClient.send(request, BodyHandlers.ofString());

        // Check if server returned success (HTTP 200)
        if (response.statusCode() != 200) {
            throw new IOException("Button command failed. Status: " + response.statusCode() 
                                  + ", Body: " + response.body());
        }
    }

    public GameState gameState() throws IOException, InterruptedException
    {
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + "/game_state"))
            .GET()
            .build();

        HttpResponse<String> response = httpClient.send(request, BodyHandlers.ofString());

        // Make sure we got a 200 OK
        if (response.statusCode() != 200) {
            throw new IOException("Failed to fetch screenshot. Status: " + response.statusCode()
                + ", Body: " + response.body());
        }

        return objectMapper.readValue(response.body(), GameState.class);
    }
}
