package com.ramprs;

import com.google.inject.Provides;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;

//import net.ramprs.api.RampRS;


@Slf4j
@PluginDescriptor(
	name = "Ramp RS Connector"
)
public class RampPlugin extends Plugin
{
	@Inject
	private Client client;

	@Inject
	private RampConfig config;

    private WebSocketManager webSocketManager;

    private ScriptManager scriptManager;

//    private RampRS ramprsApi;

    private ScheduledExecutorService executorService;

	@Override
	protected void startUp() throws Exception
	{
        log.info("RampRS Plugin starting up...");

        try {
            // Initialize the RampRS API
            if (client != null) {
//                ramprsApi = RampRS.initialize(client);
                log.info("RampRS API initialized successfully");
            } else {
                log.warn("Client is null - plugin may not function correctly");
            }

            // Initialize script manager
            scriptManager = new ScriptManager(client, config);

            // Initialize WebSocket manager
            webSocketManager = new WebSocketManager();
            webSocketManager.setCallback(new WebSocketCallbackImpl());

            // Start WebSocket connection with retry
            executorService = Executors.newSingleThreadScheduledExecutor();
            scheduleWebSocketConnection();

            log.info("RampRS Plugin started successfully");

        } catch (Exception e) {
            log.error("Failed to start RampRS Plugin", e);
            throw e;
        }
	}

	@Override
	protected void shutDown() throws Exception
	{
        log.info("RampRS Plugin shutting down...");

        try {
            if (webSocketManager != null) {
                webSocketManager.disconnect();
            }

            if (scriptManager != null) {
                scriptManager.shutdown();
            }

            if (executorService != null) {
                executorService.shutdown();
            }

            log.info("RampRS Plugin shut down successfully");

        } catch (Exception e) {
            log.error("Error shutting down RampRS Plugin", e);
        }
	}

    private void scheduleWebSocketConnection() {
        executorService.scheduleWithFixedDelay(() -> {
            try {
                if (!webSocketManager.isConnected()) {
                    int port = (config != null) ? config.webSocketPort() : 8080;
                    webSocketManager.connect("ws://localhost:" + port);
                    log.debug("Attempting WebSocket connection to port {}", port);
                }
            } catch (Exception e) {
                log.debug("WebSocket connection attempt failed: {}", e.getMessage());
            }
        }, 0, 5, TimeUnit.SECONDS);
    }

	@Subscribe
	public void onGameStateChanged(GameStateChanged gameStateChanged)
	{
		if (gameStateChanged.getGameState() == GameState.LOGGED_IN)
		{
			client.addChatMessage(ChatMessageType.GAMEMESSAGE, "", "RampRS says hello", null);
		}

        try {
            if (webSocketManager != null && webSocketManager.isConnected()) {
                String gameState = gameStateChanged.getGameState().toString();
                webSocketManager.sendGameStateUpdate(gameState);
                log.debug("Sent game state update: {}", gameState);
            }
        } catch (Exception e) {
            log.error("Error handling game state change", e);
        }
	}

    @Subscribe
    public void onGameTick(GameTick event)
    {
        try {
            if (webSocketManager != null && webSocketManager.isConnected()) {
                // Send periodic game tick data
                webSocketManager.sendGameTick();
            }
        } catch (Exception e) {
            log.debug("Error handling game tick", e);
        }
    }

    /**
     * WebSocket callback implementation
     */
    private class WebSocketCallbackImpl implements WebSocketCallback
    {
        @Override
        public void onConnected()
        {
            log.info("WebSocket connected to Electron app");

            // Send handshake message
            if (webSocketManager != null) {
                webSocketManager.sendHandshake();
            }
        }

        @Override
        public void onDisconnected()
        {
            log.info("WebSocket disconnected from Electron app");
        }

        @Override
        public void onScriptExecute(String script)
        {
            log.info("Received script execution request");

            if (scriptManager != null) {
                try {
                    scriptManager.executeScript(script);
                } catch (Exception e) {
                    log.error("Error executing script", e);
                }
            }
        }

        @Override
        public void onError(String error)
        {
            log.error("WebSocket error: {}", error);
        }
    }

	@Provides
    RampConfig provideConfig(ConfigManager configManager)
	{
		return new RampConfig() {
            @Override
            public boolean showOverlay() {
                return true;
            }

            @Override
            public int webSocketPort() {
                return 8080;
            }

            @Override
            public String webSocketHost() {
                return "localhost";
            }

            @Override
            public boolean enableDebugLogging() {
                return false;
            }

            @Override
            public boolean autoConnect() {
                return true;
            }

            @Override
            public int connectionTimeout() {
                return 5000;
            }

            @Override
            public int maxRetries() {
                return 5;
            }

            @Override
            public int retryDelay() {
                return 2000;
            }

            @Override
            public boolean enableScriptExecution() {
                return true;
            }
        };
	}
}
