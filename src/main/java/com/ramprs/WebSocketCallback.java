package com.ramprs;

/**
 * Callback interface for WebSocket events
 */
public interface WebSocketCallback
{
    /**
     * Called when WebSocket connection is established
     */
    void onConnected();

    /**
     * Called when WebSocket connection is lost
     */
    void onDisconnected();

    /**
     * Called when a script execution request is received
     * @param script The script code to execute
     */
    void onScriptExecute(String script);

    /**
     * Called when an error occurs
     * @param error The error message
     */
    void onError(String error);
}
