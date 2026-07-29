package com.testingbot.teamcity.plugin;

import java.util.List;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import jetbrains.buildServer.serverSide.STest;
import jetbrains.buildServer.serverSide.STestRun;
import jetbrains.buildServer.web.openapi.PagePlaces;
import jetbrains.buildServer.web.openapi.PlaceId;
import jetbrains.buildServer.web.openapi.PluginDescriptor;
import jetbrains.buildServer.web.openapi.PositionConstraint;
import jetbrains.buildServer.web.openapi.SimplePageExtension;
import org.jetbrains.annotations.NotNull;

public class TestResultsLink extends SimplePageExtension {

    public TestResultsLink(@NotNull PagePlaces pagePlaces, @NotNull PluginDescriptor pluginDescriptor) {
        super(pagePlaces);
        setIncludeUrl(pluginDescriptor.getPluginResourcesPath("testResultsLink.jsp"));
        setPlaceId(PlaceId.TEST_DETAILS_BLOCK);
        setPosition(PositionConstraint.first());
        setPluginName("testingbot-results");
        register();
    }

    @Override
    public void fillModel(@NotNull Map<String, Object> model, @NotNull HttpServletRequest request) {
        Object testAttr = request.getAttribute("test");
        Object testRunsAttr = request.getAttribute("testRuns");
        if (!(testAttr instanceof STest) || !(testRunsAttr instanceof List)) {
            return;
        }
        STest test = (STest) testAttr;
        List<?> testRuns = (List<?>) testRunsAttr;

        // Find the STestRun for the current STest
        for (Object item : testRuns) {
            if (!(item instanceof STestRun)) {
                continue;
            }
            STestRun testRun = (STestRun) item;
            if (testRun.getTest().getTestNameId() == test.getTestNameId()) {
                String sessionId = SessionIdParser.parseFirst(testRun.getFullText());
                if (sessionId != null) {
                    model.put("sessionId", sessionId);
                }
                return;
            }
        }
    }

    @Override
    public boolean isAvailable(@NotNull final HttpServletRequest request) {
        return true;
    }
}
