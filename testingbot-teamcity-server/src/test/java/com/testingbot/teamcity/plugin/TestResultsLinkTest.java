package com.testingbot.teamcity.plugin;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import jetbrains.buildServer.serverSide.STest;
import jetbrains.buildServer.serverSide.STestRun;
import jetbrains.buildServer.web.openapi.PagePlaces;
import jetbrains.buildServer.web.openapi.PluginDescriptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TestResultsLinkTest {

    private TestResultsLink extension;
    private HttpServletRequest request;
    private Map<String, Object> model;

    @BeforeEach
    void setUp() {
        PluginDescriptor descriptor = mock(PluginDescriptor.class);
        when(descriptor.getPluginResourcesPath(anyString())).thenReturn("/plugins/testingbot/");
        // register() in the constructor resolves the place and adds itself to it
        PagePlaces pagePlaces = mock(PagePlaces.class);
        when(pagePlaces.getPlaceById(org.mockito.ArgumentMatchers.any()))
                .thenReturn(mock(jetbrains.buildServer.web.openapi.PagePlace.class));
        extension = new TestResultsLink(pagePlaces, descriptor);
        request = mock(HttpServletRequest.class);
        model = new HashMap<>();
    }

    private STestRun testRun(long testNameId, String output) {
        STest test = mock(STest.class);
        when(test.getTestNameId()).thenReturn(testNameId);
        STestRun run = mock(STestRun.class);
        when(run.getTest()).thenReturn(test);
        when(run.getFullText()).thenReturn(output);
        return run;
    }

    private void givenRequest(Object testAttribute, Object testRunsAttribute) {
        when(request.getAttribute("test")).thenReturn(testAttribute);
        when(request.getAttribute("testRuns")).thenReturn(testRunsAttribute);
    }

    @Test
    void fillModel_shouldExposeTheSessionIdOfTheMatchingTestRun() {
        STest current = mock(STest.class);
        when(current.getTestNameId()).thenReturn(42L);
        givenRequest(current, Arrays.asList(
                testRun(7L, "TestingBotSessionID=wrongone"),
                testRun(42L, "some output\nTestingBotSessionID=abc123\nmore output")));

        extension.fillModel(model, request);

        assertEquals("abc123", model.get("sessionId"));
    }

    @Test
    void fillModel_shouldIgnoreATestRunWithoutASession() {
        STest current = mock(STest.class);
        when(current.getTestNameId()).thenReturn(42L);
        givenRequest(current, Collections.singletonList(testRun(42L, "no session here")));

        extension.fillModel(model, request);

        assertFalse(model.containsKey("sessionId"));
    }

    @Test
    void fillModel_shouldIgnoreWhenNoTestRunMatches() {
        STest current = mock(STest.class);
        when(current.getTestNameId()).thenReturn(42L);
        givenRequest(current, Collections.singletonList(testRun(7L, "TestingBotSessionID=abc123")));

        extension.fillModel(model, request);

        assertFalse(model.containsKey("sessionId"));
    }

    @Test
    void fillModel_shouldTolerateMissingRequestAttributes() {
        givenRequest(null, null);

        extension.fillModel(model, request);

        assertFalse(model.containsKey("sessionId"));
    }

    @Test
    void fillModel_shouldTolerateAttributesOfAnUnexpectedType() {
        // Guards the unchecked cast this used to do blindly
        givenRequest("not an STest", "not a list");

        extension.fillModel(model, request);

        assertFalse(model.containsKey("sessionId"));
    }

    @Test
    void fillModel_shouldSkipEntriesThatAreNotTestRuns() {
        STest current = mock(STest.class);
        when(current.getTestNameId()).thenReturn(42L);
        givenRequest(current, Arrays.asList("junk", testRun(42L, "TestingBotSessionID=abc123")));

        extension.fillModel(model, request);

        assertEquals("abc123", model.get("sessionId"));
    }
}
