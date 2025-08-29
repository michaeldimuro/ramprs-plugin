package com.ramprs;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;
import net.runelite.api.GameState;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Manages WebSocket connection to the Electron app
 */
@Slf4j
public class WebSocketManager
{
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AtomicBoolean connected = new AtomicBoolean(false);

    private WebSocketClient webSocketClient;
    private WebSocketCallback callback;
    private String serverUrl;

    /**
     * Set the callback for WebSocket events
     */
    public void setCallback(WebSocketCallback callback) {
        this.callback = callback;
    }

    /**
     * Connect to the WebSocket server
     */
    public void connect(String url) {
        try {
            this.serverUrl = url;
            URI serverUri = new URI(url);

            webSocketClient = new WebSocketClient(serverUri) {
                @Override
                public void onOpen(ServerHandshake handshake) {
                    connected.set(true);
                    log.info("WebSocket connection opened to {}", serverUrl);

                    if (callback != null) {
                        callback.onConnected();
                    }
                }

                @Override
                public void onMessage(String message) {
                    log.debug("Received WebSocket message: {}", message);
                    handleMessage(message);
                }

                @Override
                public void onClose(int code, String reason, boolean remote) {
                    connected.set(false);
                    log.info("WebSocket connection closed: {} - {}", code, reason);

                    if (callback != null) {
                        callback.onDisconnected();
                    }
                }

                @Override
                public void onError(Exception ex) {
                    connected.set(false);
                    log.error("WebSocket error", ex);

                    if (callback != null) {
                        callback.onError(ex.getMessage());
                    }
                }
            };

            webSocketClient.connect();

        } catch (Exception e) {
            log.error("Failed to connect to WebSocket server", e);
            connected.set(false);
        }
    }

    /**
     * Disconnect from the WebSocket server
     */
    public void disconnect() {
        try {
            if (webSocketClient != null && webSocketClient.isOpen()) {
                webSocketClient.close();
            }
            connected.set(false);
        } catch (Exception e) {
            log.error("Error disconnecting WebSocket", e);
        }
    }

    /**
     * Check if connected to WebSocket server
     */
    public boolean isConnected() {
        return connected.get() && webSocketClient != null && webSocketClient.isOpen();
    }

    /**
     * Send handshake message to establish communication
     */
    public void sendHandshake() {
        try {
            Map<String, Object> handshake = new HashMap<>();
            handshake.put("type", "handshake");
            handshake.put("source", "runelite-plugin");
            handshake.put("version", "1.0.0");
            handshake.put("timestamp", System.currentTimeMillis());

            sendMessage(handshake);
            log.debug("Sent handshake message");

        } catch (Exception e) {
            log.error("Failed to send handshake", e);
        }
    }

    /**
     * Send game state update
     */
    public void sendGameStateUpdate(String gameState) {
        try {
            Map<String, Object> message = new HashMap<>();
            message.put("type", "gameState");
            message.put("state", gameState);
            message.put("timestamp", System.currentTimeMillis());

            sendMessage(message);

        } catch (Exception e) {
            log.error("Failed to send game state update", e);
        }
    }

    /**
     * Send game tick notification
     */
    public void sendGameTick() {
        try {
            Map<String, Object> message = new HashMap<>();
            message.put("type", "gameTick");
            message.put("timestamp", System.currentTimeMillis());

            sendMessage(message);

        } catch (Exception e) {
            log.debug("Failed to send game tick", e);
        }
    }

    /**
     * Send a generic message
     */
    private void sendMessage(Map<String, Object> message) {
        try {
            if (isConnected()) {
                String json = objectMapper.writeValueAsString(message);
                webSocketClient.send(json);
            } else {
                log.debug("Cannot send message - WebSocket not connected");
            }
        } catch (Exception e) {
            log.error("Failed to send WebSocket message", e);
        }
    }

    /**
     * Handle incoming WebSocket messages
     */
    private void handleMessage(String message) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> data = objectMapper.readValue(message, Map.class);

            String type = (String) data.get("type");

            if (type == null) {
                log.warn("Received message without type: {}", message);
                return;
            }

            switch (type) {
                case "executeScript":
                    String script = (String) data.get("script");
                    if (script != null && callback != null) {
                        callback.onScriptExecute(script);
                    }
                    break;

                case "ping":
                    sendPong();
                    break;

                case "config":
                    handleConfigUpdate(data);
                    break;

                default:
                    log.debug("Unknown message type: {}", type);
                    break;
            }

        } catch (Exception e) {
            log.error("Error processing WebSocket message: {}", message, e);
        }
    }

    /**
     * Send pong response
     */
    private void sendPong() {
        try {
            Map<String, Object> pong = new HashMap<>();
            pong.put("type", "pong");
            pong.put("timestamp", System.currentTimeMillis());

            sendMessage(pong);

        } catch (Exception e) {
            log.error("Failed to send pong", e);
        }
    }

    /**
     * Handle configuration updates
     */
    private void handleConfigUpdate(Map<String, Object> data) {
        log.info("Received configuration update: {}", data);
        // Configuration updates would be applied here
    }
}