package com.testingbot.teamcity.plugin;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import jetbrains.buildServer.agent.BuildProgressLogger;
import jetbrains.buildServer.log.Loggers;

/**
 * Runs the TestingBot Tunnel as a separate process.
 *
 * The tunnel is a daemon that calls System.exit() on failure and installs its
 * own shutdown hooks, so running it inside the build agent JVM lets it take the
 * agent down with it. Keeping it in its own process means a failing tunnel can
 * only ever kill itself.
 */
final class TunnelProcess {

    static final long DEFAULT_READY_TIMEOUT_SECONDS = 120;
    private static final long STOP_TIMEOUT_SECONDS = 30;

    private final Process process;
    private final File readyFile;

    private TunnelProcess(Process process, File readyFile) {
        this.process = process;
        this.readyFile = readyFile;
    }

    static TunnelProcess start(String key, String secret, String tunnelIdentifier,
                               File workingDirectory, String classpath,
                               BuildProgressLogger buildLogger) throws IOException {
        File readyFile = new File(workingDirectory, "testingbot-tunnel-ready-" + System.nanoTime());
        // The tunnel touches this file once it is usable; make sure a stale one
        // never makes us report success immediately.
        if (readyFile.exists() && !readyFile.delete()) {
            throw new IOException("Could not remove stale ready file " + readyFile);
        }

        List<String> command = new ArrayList<>();
        command.add(javaExecutable());
        command.add("-cp");
        command.add(classpath);
        command.add("com.testingbot.tunnel.App");
        command.add("--readyfile");
        command.add(readyFile.getAbsolutePath());
        if (tunnelIdentifier != null && !tunnelIdentifier.trim().isEmpty()) {
            command.add("--tunnel-identifier");
            command.add(tunnelIdentifier.trim());
        }

        ProcessBuilder processBuilder = new ProcessBuilder(command);
        processBuilder.directory(workingDirectory);
        processBuilder.redirectErrorStream(true);
        // Passed through the environment rather than the command line so the
        // secret does not show up in the process list.
        processBuilder.environment().put("TESTINGBOT_KEY", key);
        processBuilder.environment().put("TESTINGBOT_SECRET", secret);

        Process process = processBuilder.start();
        TunnelProcess tunnel = new TunnelProcess(process, readyFile);
        tunnel.pumpOutputTo(buildLogger);
        return tunnel;
    }

    boolean waitUntilReady(BuildProgressLogger buildLogger) {
        return waitUntilReady(buildLogger, DEFAULT_READY_TIMEOUT_SECONDS);
    }

    /**
     * @return true when the tunnel reported itself ready before the timeout
     */
    boolean waitUntilReady(BuildProgressLogger buildLogger, long timeoutSeconds) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds);
        while (System.nanoTime() < deadline) {
            if (readyFile.exists()) {
                return true;
            }
            if (!process.isAlive()) {
                buildLogger.warning("TestingBot Tunnel exited with code " + process.exitValue()
                        + " before it became ready");
                return false;
            }
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        buildLogger.warning("TestingBot Tunnel did not become ready within "
                + timeoutSeconds + " seconds");
        return false;
    }

    boolean isAlive() {
        return process.isAlive();
    }

    void stop(BuildProgressLogger buildLogger) {
        if (!process.isAlive()) {
            cleanUpReadyFile();
            return;
        }
        // Ask politely first so the tunnel can tear down its server side.
        process.destroy();
        try {
            if (!process.waitFor(STOP_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                buildLogger.warning("TestingBot Tunnel did not stop within "
                        + STOP_TIMEOUT_SECONDS + " seconds, killing it");
                process.destroyForcibly();
                process.waitFor(STOP_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            process.destroyForcibly();
        } finally {
            cleanUpReadyFile();
        }
    }

    private void cleanUpReadyFile() {
        if (readyFile.exists() && !readyFile.delete()) {
            Loggers.AGENT.warn("Could not delete TestingBot ready file " + readyFile);
        }
    }

    private void pumpOutputTo(final BuildProgressLogger buildLogger) {
        Thread pump = new Thread(() -> {
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    buildLogger.message("[TestingBot Tunnel] " + line);
                }
            } catch (IOException e) {
                Loggers.AGENT.warn("Could not read TestingBot Tunnel output", e);
            }
        }, "TestingBot Tunnel output");
        pump.setDaemon(true);
        pump.start();
    }

    private static String javaExecutable() {
        String java = System.getProperty("os.name").toLowerCase().contains("win") ? "java.exe" : "java";
        return new File(new File(System.getProperty("java.home"), "bin"), java).getAbsolutePath();
    }

    /**
     * The tunnel jar and its dependencies are packaged next to this class in the
     * agent plugin's lib directory.
     */
    static String pluginLibClasspath() throws IOException {
        try {
            File thisJar = new File(TunnelProcess.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            File libDirectory = thisJar.getParentFile();
            if (libDirectory == null || !libDirectory.isDirectory()) {
                throw new IOException("Could not locate the plugin lib directory next to " + thisJar);
            }
            return libDirectory.getAbsolutePath() + File.separator + "*";
        } catch (URISyntaxException e) {
            throw new IOException("Could not locate the TestingBot Tunnel jar", e);
        }
    }
}
