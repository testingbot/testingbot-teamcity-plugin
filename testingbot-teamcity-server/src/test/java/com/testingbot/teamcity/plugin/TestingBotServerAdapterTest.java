package com.testingbot.teamcity.plugin;

import com.testingbot.models.TestingbotTest;
import com.testingbot.testingbotrest.TestingbotREST;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import jetbrains.buildServer.messages.Status;
import jetbrains.buildServer.serverSide.SBuildFeatureDescriptor;
import jetbrains.buildServer.serverSide.SBuildServer;
import jetbrains.buildServer.serverSide.SBuildType;
import jetbrains.buildServer.serverSide.SRunningBuild;
import jetbrains.buildServer.serverSide.buildLog.BuildLog;
import jetbrains.buildServer.serverSide.buildLog.LogMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TestingBotServerAdapterTest {

    private SRunningBuild build;
    private SBuildType buildType;
    private TestingbotREST rest;

    /** Adapter with the REST client stubbed out, so no test touches the network. */
    private TestingBotServerAdapter adapterReturning(final TestingbotTest test) {
        rest = mock(TestingbotREST.class);
        when(rest.getTest(org.mockito.ArgumentMatchers.anyString())).thenReturn(test);
        return new TestingBotServerAdapter(mock(SBuildServer.class)) {
            @Override
            TestingbotREST createRestClient(String key, String secret) {
                return rest;
            }
        };
    }

    @BeforeEach
    void setUp() {
        build = mock(SRunningBuild.class);
        buildType = mock(SBuildType.class);
        when(build.getBuildType()).thenReturn(buildType);
        when(build.getBuildTypeExternalId()).thenReturn("MyProject_Build");
        when(build.getBuildNumber()).thenReturn("42");
        when(build.getBuildId()).thenReturn(7L);
        when(build.getTags()).thenReturn(Collections.emptyList());
    }

    private void withFeature(String key, String secret) {
        Map<String, String> parameters = new HashMap<>();
        parameters.put(Constants.TB_KEY, key);
        parameters.put(Constants.TB_SECRET, secret);
        SBuildFeatureDescriptor feature = mock(SBuildFeatureDescriptor.class);
        when(feature.getType()).thenReturn(Constants.BUILD_FEATURE_TYPE);
        when(feature.getParameters()).thenReturn(parameters);
        when(buildType.getBuildFeatures()).thenReturn(Collections.singletonList(feature));
    }

    private void withBuildLog(String... lines) {
        BuildLog log = mock(BuildLog.class);
        LogMessage[] messages = new LogMessage[lines.length];
        for (int i = 0; i < lines.length; i++) {
            messages[i] = new LogMessage(lines[i], Status.NORMAL, new Date(), null, false, 0);
        }
        when(log.getMessagesIterator()).thenReturn(Arrays.asList(messages).iterator());
        when(build.getBuildLog()).thenReturn(log);
    }

    @SuppressWarnings("unchecked")
    private List<String> capturedTags() {
        ArgumentCaptor<List<String>> captor = ArgumentCaptor.forClass(List.class);
        verify(build).setTags(captor.capture());
        return captor.getValue();
    }

    @Test
    void buildFinished_shouldTagTheBuildWithEverySessionItFinds() {
        withFeature("key", "secret");
        withBuildLog("starting",
                "TestingBotSessionID=abc123",
                "TestingBotSessionID=def456 and some trailing text",
                "done");

        adapterReturning(null).buildFinished(build);

        assertEquals(Arrays.asList("abc123", "def456"), capturedTags());
    }

    @Test
    void buildFinished_shouldKeepTagsTheBuildAlreadyHad() {
        when(build.getTags()).thenReturn(Arrays.asList("nightly", "smoke"));
        withFeature("key", "secret");
        withBuildLog("TestingBotSessionID=abc123");

        adapterReturning(null).buildFinished(build);

        // Regression: setTags used to replace the list and drop existing tags
        assertEquals(Arrays.asList("nightly", "smoke", "abc123"), capturedTags());
    }

    @Test
    void buildFinished_shouldNotTagTheSameSessionTwice() {
        withFeature("key", "secret");
        withBuildLog("TestingBotSessionID=abc123", "TestingBotSessionID=abc123");

        adapterReturning(null).buildFinished(build);

        assertEquals(Collections.singletonList("abc123"), capturedTags());
    }

    @Test
    void buildFinished_shouldNotTouchBuildsWithoutSessions() {
        withFeature("key", "secret");
        withBuildLog("nothing to see here");

        adapterReturning(null).buildFinished(build);

        verify(build, never()).setTags(anyList());
    }

    @Test
    void buildFinished_shouldIgnoreBuildsWithoutTheFeature() {
        when(buildType.getBuildFeatures()).thenReturn(Collections.emptyList());

        adapterReturning(null).buildFinished(build);

        // The build log must not even be read for the vast majority of builds
        verify(build, never()).getBuildLog();
        verify(build, never()).setTags(anyList());
    }

    @Test
    void buildFinished_shouldIgnoreBuildsWithBlankCredentials() {
        withFeature("", "  ");

        adapterReturning(null).buildFinished(build);

        verify(build, never()).getBuildLog();
        verify(build, never()).setTags(anyList());
    }

    @Test
    void buildFinished_shouldSurviveADeletedBuildConfiguration() {
        when(build.getBuildType()).thenReturn(null);

        adapterReturning(null).buildFinished(build);

        verify(build, never()).setTags(anyList());
    }

    @Test
    void buildFinished_shouldReportTheBuildNumberBackToTestingBot() {
        withFeature("key", "secret");
        withBuildLog("TestingBotSessionID=abc123");
        TestingbotTest test = new TestingbotTest();
        test.setSuccess(true);

        adapterReturning(test).buildFinished(build);

        assertEquals("MyProject_Build42", test.getBuild());
        verify(rest).updateTest(test);
    }

    @Test
    void buildFinished_shouldStillTagWhenTheApiCallFails() {
        withFeature("key", "secret");
        withBuildLog("TestingBotSessionID=abc123");
        rest = mock(TestingbotREST.class);
        when(rest.getTest(org.mockito.ArgumentMatchers.anyString()))
                .thenThrow(new RuntimeException("401 Unauthorized"));
        TestingBotServerAdapter adapter = new TestingBotServerAdapter(mock(SBuildServer.class)) {
            @Override
            TestingbotREST createRestClient(String key, String secret) {
                return rest;
            }
        };

        adapter.buildFinished(build);

        // A failing API must not cost the build its tags, nor throw out of the listener
        assertEquals(Collections.singletonList("abc123"), capturedTags());
    }
}
