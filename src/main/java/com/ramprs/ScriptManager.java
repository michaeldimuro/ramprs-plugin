package com.ramprs;

import groovy.lang.Binding;
import groovy.lang.GroovyShell;
import groovy.lang.Script;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
//import net.ramprs.api.RampRS;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Manages script execution within the plugin
 */
@Slf4j
public class ScriptManager
{
    private final Client client;
    private final RampConfig config;
    private final ExecutorService executorService;
    private final GroovyShell groovyShell;
    private final AtomicInteger scriptIdCounter = new AtomicInteger(0);
    private final ConcurrentHashMap<String, Future<?>> runningScripts = new ConcurrentHashMap<>();

    public ScriptManager(Client client, RampConfig config)
    {
        this.client = client;
        this.config = config;
        this.executorService = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "RampRS-Script-" + scriptIdCounter.incrementAndGet());
            t.setDaemon(true);
            return t;
        });

        // Initialize Groovy shell with RampRS API bindings
        Binding binding = new Binding();
        if (client != null) {
            binding.setVariable("client", client);
//            binding.setVariable("ramprs", RampRS.initialize(client));
        }
        binding.setVariable("log", log);

        this.groovyShell = new GroovyShell(binding);

        log.info("ScriptManager initialized");
    }

    /**
     * Execute a script asynchronously
     */
    public String executeScript(String scriptCode) {
        return executeScript(scriptCode, null);
    }

    /**
     * Execute a script with a specific ID
     */
    public String executeScript(String scriptCode, String scriptId) {
        if (scriptId == null) {
            scriptId = "script-" + scriptIdCounter.incrementAndGet();
        }

        final String finalScriptId = scriptId;

        try {
            log.info("Executing script: {}", finalScriptId);

            if (config != null && !config.enableScriptExecution()) {
                log.warn("Script execution is disabled in configuration");
                return finalScriptId;
            }

            Future<?> scriptFuture = executorService.submit(() -> {
                try {
                    // Update binding with current state
                    Binding binding = groovyShell.getContext();
                    binding.setVariable("scriptId", finalScriptId);

                    // Parse and execute the script
                    Script script = groovyShell.parse(scriptCode, finalScriptId);
                    Object result = script.run();

                    log.info("Script {} completed successfully with result: {}", finalScriptId, result);

                } catch (Exception e) {
                    log.error("Script {} execution failed", finalScriptId, e);
                } finally {
                    runningScripts.remove(finalScriptId);
                }
            });

            runningScripts.put(finalScriptId, scriptFuture);

            log.debug("Script {} queued for execution", finalScriptId);
            return finalScriptId;

        } catch (Exception e) {
            log.error("Failed to execute script: {}", finalScriptId, e);
            return finalScriptId;
        }
    }

    /**
     * Stop a running script
     */
    public boolean stopScript(String scriptId) {
        try {
            Future<?> scriptFuture = runningScripts.get(scriptId);
            if (scriptFuture != null) {
                boolean cancelled = scriptFuture.cancel(true);
                runningScripts.remove(scriptId);
                log.info("Script {} stopped: {}", scriptId, cancelled);
                return cancelled;
            } else {
                log.warn("Script {} not found or already completed", scriptId);
                return false;
            }
        } catch (Exception e) {
            log.error("Failed to stop script: {}", scriptId, e);
            return false;
        }
    }

    /**
     * Stop all running scripts
     */
    public void stopAllScripts() {
        try {
            log.info("Stopping all running scripts ({} total)", runningScripts.size());

            for (Map.Entry<String, Future<?>> entry : runningScripts.entrySet()) {
                try {
                    entry.getValue().cancel(true);
                    log.debug("Stopped script: {}", entry.getKey());
                } catch (Exception e) {
                    log.error("Failed to stop script: {}", entry.getKey(), e);
                }
            }

            runningScripts.clear();
            log.info("All scripts stopped");

        } catch (Exception e) {
            log.error("Error stopping all scripts", e);
        }
    }

    /**
     * Get the number of running scripts
     */
    public int getRunningScriptCount() {
        return runningScripts.size();
    }

    /**
     * Check if a script is running
     */
    public boolean isScriptRunning(String scriptId) {
        Future<?> future = runningScripts.get(scriptId);
        return future != null && !future.isDone() && !future.isCancelled();
    }

    /**
     * Get all running script IDs
     */
    public String[] getRunningScriptIds() {
        return runningScripts.keySet().toArray(new String[0]);
    }

    /**
     * Shutdown the script manager
     */
    public void shutdown() {
        try {
            log.info("Shutting down ScriptManager");

            stopAllScripts();

            executorService.shutdown();

            if (!executorService.awaitTermination(5, java.util.concurrent.TimeUnit.SECONDS)) {
                log.warn("Script executor did not terminate cleanly, forcing shutdown");
                executorService.shutdownNow();
            }

            log.info("ScriptManager shutdown complete");

        } catch (Exception e) {
            log.error("Error shutting down ScriptManager", e);
        }
    }
}