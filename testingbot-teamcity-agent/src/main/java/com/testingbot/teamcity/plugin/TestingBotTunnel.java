package com.testingbot.teamcity.plugin;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import jetbrains.buildServer.agent.AgentBuildFeature;
import jetbrains.buildServer.agent.AgentLifeCycleAdapter;
import jetbrains.buildServer.agent.AgentLifeCycleListener;
import jetbrains.buildServer.agent.AgentRunningBuild;
import jetbrains.buildServer.agent.BuildFinishedStatus;
import jetbrains.buildServer.agent.BuildProgressLogger;
import jetbrains.buildServer.log.Loggers;
import jetbrains.buildServer.util.EventDispatcher;
import org.jetbrains.annotations.NotNull;

public class TestingBotTunnel extends AgentLifeCycleAdapter {

    private final Map<Long, TunnelProcess> tunnels = new ConcurrentHashMap<>();

    public TestingBotTunnel(@NotNull EventDispatcher<AgentLifeCycleListener> eventDispatcher) {
        Loggers.AGENT.info("TestingBotTunnel AgentLifeCycleAdapter ready");
        eventDispatcher.addListener(this);
    }

    @Override
    public void buildStarted(@NotNull AgentRunningBuild runningBuild) {
        Collection<AgentBuildFeature> features = runningBuild.getBuildFeaturesOfType(Constants.BUILD_FEATURE_TYPE);
        if (features.isEmpty()) {
            return;
        }
        BuildProgressLogger buildLogger = runningBuild.getBuildLogger();
        for (AgentBuildFeature feature : features) {
            String key = feature.getParameters().get(Constants.TB_KEY);
            String secret = feature.getParameters().get(Constants.TB_SECRET);
            if (isBlank(key) || isBlank(secret)) {
                buildLogger.warning("The TestingBot build feature is enabled, but the TestingBot Key/Secret are not configured");
                continue;
            }

            // Make sure the secret is scrambled if it ever appears in the build log
            runningBuild.getPasswordReplacer().addPassword(secret);

            buildLogger.message("Setting TestingBot environment variables");
            runningBuild.addSharedEnvironmentVariable(Constants.TB_KEY, key);
            runningBuild.addSharedEnvironmentVariable(Constants.TB_SECRET, secret);
            runningBuild.addSharedEnvironmentVariable(Constants.BUILD_ID,
                    runningBuild.getBuildTypeExternalId() + runningBuild.getBuildNumber());

            if (shouldStartTunnel(feature) && !tunnels.containsKey(runningBuild.getBuildId())) {
                startTunnel(runningBuild, buildLogger, key, secret);
            }
        }
    }

    private void startTunnel(AgentRunningBuild runningBuild, BuildProgressLogger buildLogger,
                             String key, String secret) {
        try {
            buildLogger.message("Starting TestingBot Tunnel");
            TunnelProcess tunnel = TunnelProcess.start(key, secret,
                    runningBuild.getBuildTypeExternalId() + runningBuild.getBuildNumber(),
                    runningBuild.getBuildTempDirectory(), TunnelProcess.pluginLibClasspath(), buildLogger);
            tunnels.put(runningBuild.getBuildId(), tunnel);
            if (tunnel.waitUntilReady(buildLogger)) {
                buildLogger.message("TestingBot Tunnel is ready");
            } else {
                buildLogger.warning("TestingBot Tunnel is not ready, tests may not be able to reach internal hosts");
            }
        } catch (Exception e) {
            buildLogger.warning("TestingBot Tunnel failure: " + e.getMessage());
            Loggers.AGENT.warn("TestingBot Tunnel failed to start", e);
        }
    }

    @Override
    public void beforeBuildFinish(@NotNull final AgentRunningBuild build, @NotNull BuildFinishedStatus buildStatus) {
        stopTunnel(build);
    }

    @Override
    public void buildFinished(@NotNull final AgentRunningBuild build, @NotNull BuildFinishedStatus buildStatus) {
        // Safety net in case beforeBuildFinish was not invoked
        stopTunnel(build);
    }

    private void stopTunnel(AgentRunningBuild build) {
        TunnelProcess tunnel = tunnels.remove(build.getBuildId());
        if (tunnel == null) {
            return;
        }
        BuildProgressLogger buildLogger = build.getBuildLogger();
        buildLogger.message("Stopping TestingBot Tunnel");
        try {
            tunnel.stop(buildLogger);
        } catch (Exception e) {
            Loggers.AGENT.warn("Failed to stop TestingBot Tunnel", e);
        }
    }

    private boolean shouldStartTunnel(AgentBuildFeature feature) {
        return "true".equalsIgnoreCase(feature.getParameters().get(Constants.TB_TUNNEL));
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
