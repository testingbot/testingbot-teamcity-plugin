package com.testingbot.teamcity.plugin;

import java.io.File;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import jetbrains.buildServer.agent.BuildProgressLogger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Launches the real TestingBot Tunnel jar with credentials that cannot work.
 *
 * The point of running the tunnel out of process is that this can no longer take
 * the host JVM down with it: before, the same scenario terminated the whole
 * build agent. If that regressed, these tests would not fail, they would kill
 * the Gradle test JVM.
 */
class TunnelProcessTest {

    private static String tunnelClasspath() {
        String classpath = System.getProperty("testingbot.tunnel.classpath");
        assertNotNull(classpath, "testingbot.tunnel.classpath must be set by the build");
        return classpath;
    }

    @Test
    void badCredentials_shouldNotBeReady_andShouldNotKillThisJvm(@TempDir Path tempDir) throws Exception {
        RecordingLogger logger = new RecordingLogger();

        TunnelProcess tunnel = TunnelProcess.start("not-a-real-key", "not-a-real-secret",
                "unit-test", tempDir.toFile(), tunnelClasspath(), logger.asBuildProgressLogger());
        try {
            assertFalse(tunnel.waitUntilReady(logger.asBuildProgressLogger(), 45),
                    "a tunnel with invalid credentials must never report itself ready");
        } finally {
            tunnel.stop(logger.asBuildProgressLogger());
        }

        // Reaching this line at all is the assertion that matters.
        assertFalse(tunnel.isAlive(), "the tunnel process should be gone after stop()");
    }

    @Test
    void start_shouldStreamTunnelOutputToTheBuildLog(@TempDir Path tempDir) throws Exception {
        RecordingLogger logger = new RecordingLogger();

        TunnelProcess tunnel = TunnelProcess.start("not-a-real-key", "not-a-real-secret",
                "unit-test", tempDir.toFile(), tunnelClasspath(), logger.asBuildProgressLogger());
        try {
            tunnel.waitUntilReady(logger.asBuildProgressLogger(), 45);
        } finally {
            tunnel.stop(logger.asBuildProgressLogger());
        }

        // The version banner only appears if the real App class actually ran, so
        // this also proves the classpath and main class are wired up correctly
        // rather than the JVM dying on a ClassNotFoundException.
        assertTrue(logger.messages.stream()
                        .anyMatch(m -> m.startsWith("[TestingBot Tunnel]") && m.contains("TestingBot Tunnel v")),
                "expected the tunnel version banner in the build log, got: " + logger.messages);
    }

    @Test
    void stop_shouldRemoveTheReadyFile(@TempDir Path tempDir) throws Exception {
        RecordingLogger logger = new RecordingLogger();

        TunnelProcess tunnel = TunnelProcess.start("not-a-real-key", "not-a-real-secret",
                null, tempDir.toFile(), tunnelClasspath(), logger.asBuildProgressLogger());
        tunnel.waitUntilReady(logger.asBuildProgressLogger(), 10);
        tunnel.stop(logger.asBuildProgressLogger());

        File[] leftovers = tempDir.toFile().listFiles(
                (dir, name) -> name.startsWith("testingbot-tunnel-ready-"));
        assertNotNull(leftovers);
        assertEquals(0, leftovers.length, "ready file should be cleaned up on stop");
    }

    /**
     * BuildProgressLogger has a large surface we do not need here, so it is
     * proxied and only the two methods TunnelProcess calls are recorded.
     */
    private static final class RecordingLogger {
        final List<String> messages = new CopyOnWriteArrayList<>();

        BuildProgressLogger asBuildProgressLogger() {
            return (BuildProgressLogger) Proxy.newProxyInstance(
                    getClass().getClassLoader(),
                    new Class<?>[]{BuildProgressLogger.class},
                    (proxy, method, args) -> {
                        String name = method.getName();
                        if (("message".equals(name) || "warning".equals(name)) && args != null && args.length > 0) {
                            messages.add(String.valueOf(args[0]));
                        }
                        return null;
                    });
        }
    }
}
