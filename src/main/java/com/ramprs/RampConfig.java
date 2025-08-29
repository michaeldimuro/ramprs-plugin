package com.ramprs;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

@ConfigGroup("ramprs")
public interface RampConfig extends Config
{
//	@ConfigItem(
//		keyName = "greeting",
//		name = "Welcome Greeting",
//		description = "The message to show to the user when they login"
//	)
//	default String greeting()
//	{
//		return "Hello";
//	}

    /**
     * Whether to show the RampRS status overlay
     */
    boolean showOverlay();

    /**
     * Port number for WebSocket connection to Electron app
     */
    int webSocketPort();

    /**
     * Host for WebSocket connection
     */
    String webSocketHost();

    /**
     * Whether to enable debug logging
     */
    boolean enableDebugLogging();

    /**
     * Whether to automatically connect on startup
     */
    boolean autoConnect();

    /**
     * Connection timeout in milliseconds
     */
    int connectionTimeout();

    /**
     * Maximum number of connection retries
     */
    int maxRetries();

    /**
     * Delay between retries in milliseconds
     */
    int retryDelay();

    /**
     * Whether to enable script execution
     */
    boolean enableScriptExecution();
}
