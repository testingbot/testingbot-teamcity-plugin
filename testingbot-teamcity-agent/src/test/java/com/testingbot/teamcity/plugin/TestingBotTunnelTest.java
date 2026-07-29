package com.testingbot.teamcity.plugin;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import jetbrains.buildServer.agent.AgentBuildFeature;
import jetbrains.buildServer.agent.AgentLifeCycleListener;
import jetbrains.buildServer.agent.AgentRunningBuild;
import jetbrains.buildServer.agent.BuildProgressLogger;
import jetbrains.buildServer.util.EventDispatcher;
import jetbrains.buildServer.util.PasswordReplacer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TestingBotTunnelTest {

    private TestingBotTunnel tunnel;
    private AgentRunningBuild build;
    private PasswordReplacer passwordReplacer;
    private BuildProgressLogger buildLogger;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        tunnel = new TestingBotTunnel(mock(EventDispatcher.class));

        build = mock(AgentRunningBuild.class);
        passwordReplacer = mock(PasswordReplacer.class);
        buildLogger = mock(BuildProgressLogger.class);

        when(build.getPasswordReplacer()).thenReturn(passwordReplacer);
        when(build.getBuildLogger()).thenReturn(buildLogger);
        when(build.getBuildTypeExternalId()).thenReturn("MyProject_Build");
        when(build.getBuildNumber()).thenReturn("42");
        when(build.getBuildId()).thenReturn(1L);
    }

    private AgentBuildFeature feature(String key, String secret, String tunnelEnabled) {
        Map<String, String> parameters = new HashMap<>();
        parameters.put(Constants.TB_KEY, key);
        parameters.put(Constants.TB_SECRET, secret);
        parameters.put(Constants.TB_TUNNEL, tunnelEnabled);
        AgentBuildFeature feature = mock(AgentBuildFeature.class);
        when(feature.getParameters()).thenReturn(parameters);
        return feature;
    }

    private void withFeature(AgentBuildFeature feature) {
        when(build.getBuildFeaturesOfType(Constants.BUILD_FEATURE_TYPE))
                .thenReturn(feature == null ? Collections.emptyList() : Collections.singletonList(feature));
    }

    @Test
    void buildStarted_shouldRegisterTheSecretWithThePasswordReplacer() {
        withFeature(feature("my-key", "my-secret", "false"));

        tunnel.buildStarted(build);

        // Without this TeamCity does not mask the secret in the build log
        verify(passwordReplacer).addPassword("my-secret");
    }

    @Test
    void buildStarted_shouldNotMaskTheKey() {
        withFeature(feature("my-key", "my-secret", "false"));

        tunnel.buildStarted(build);

        // The key is not sensitive and masking it would corrupt unrelated output
        verify(passwordReplacer, never()).addPassword("my-key");
    }

    @Test
    void buildStarted_shouldExportTheEnvironmentVariables() {
        withFeature(feature("my-key", "my-secret", "false"));

        tunnel.buildStarted(build);

        verify(build).addSharedEnvironmentVariable(Constants.TB_KEY, "my-key");
        verify(build).addSharedEnvironmentVariable(Constants.TB_SECRET, "my-secret");
        verify(build).addSharedEnvironmentVariable(Constants.BUILD_ID, "MyProject_Build42");
    }

    @Test
    void buildStarted_shouldDoNothingWithoutTheBuildFeature() {
        withFeature(null);

        tunnel.buildStarted(build);

        verify(build, never()).addSharedEnvironmentVariable(anyString(), anyString());
        verify(passwordReplacer, never()).addPassword(anyString());
    }

    @Test
    void buildStarted_shouldWarnAndSkipWhenCredentialsAreMissing() {
        withFeature(feature("", "   ", "false"));

        tunnel.buildStarted(build);

        verify(buildLogger).warning(anyString());
        verify(build, never()).addSharedEnvironmentVariable(eq(Constants.TB_KEY), anyString());
        // Never hand a blank value to the password replacer: it would mask everything
        verify(passwordReplacer, never()).addPassword(anyString());
    }

    @Test
    void stoppingABuildThatNeverStartedATunnel_shouldBeHarmless() {
        withFeature(feature("my-key", "my-secret", "false"));
        tunnel.buildStarted(build);

        // beforeBuildFinish and buildFinished both run; the second must be a no-op
        tunnel.beforeBuildFinish(build, jetbrains.buildServer.agent.BuildFinishedStatus.FINISHED_SUCCESS);
        tunnel.buildFinished(build, jetbrains.buildServer.agent.BuildFinishedStatus.FINISHED_SUCCESS);

        verify(buildLogger, never()).message("Stopping TestingBot Tunnel");
    }
}
