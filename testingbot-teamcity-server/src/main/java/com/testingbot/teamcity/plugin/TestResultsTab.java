package com.testingbot.teamcity.plugin;

import com.testingbot.models.TestingbotTest;
import com.testingbot.models.TestingbotTestBuildCollection;
import com.testingbot.testingbotrest.TestingbotREST;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import jetbrains.buildServer.log.Loggers;
import jetbrains.buildServer.serverSide.SBuild;
import jetbrains.buildServer.serverSide.SBuildFeatureDescriptor;
import jetbrains.buildServer.serverSide.SBuildServer;
import jetbrains.buildServer.serverSide.SBuildType;
import jetbrains.buildServer.util.StringUtil;
import jetbrains.buildServer.web.openapi.PagePlaces;
import jetbrains.buildServer.web.openapi.PlaceId;
import jetbrains.buildServer.web.openapi.PluginDescriptor;
import jetbrains.buildServer.web.openapi.ViewLogTab;
import org.jetbrains.annotations.NotNull;

public class TestResultsTab extends ViewLogTab {

    private final PluginDescriptor descriptor;

    public TestResultsTab(@NotNull PagePlaces pagePlaces, @NotNull final SBuildServer server,
                              @NotNull PluginDescriptor descriptor) {
        super("TestingBot", "testingbot-results", pagePlaces, server);
        this.descriptor = descriptor;
        setPlaceId(PlaceId.BUILD_RESULTS_TAB);
        setIncludeUrl(descriptor.getPluginResourcesPath("logTab.jsp"));
        register();
    }

    @Override
    protected void fillModel(@NotNull Map<String, Object> model, @NotNull HttpServletRequest request, @NotNull SBuild build) {
        // Images are served from the plugin rather than testingbot.com so the tab
        // also renders on TeamCity servers without outbound internet access.
        model.put("pluginResourcesPath", descriptor.getPluginResourcesPath(""));
        String sessionId = request.getParameter("sessionId");
        if (StringUtil.isNotEmpty(sessionId)) {
            showTestDetails(sessionId, model, build);
        } else {
            showTestOverview(model, request, build);
        }
    }

    private SBuildFeatureDescriptor getTBBuildFeature(SBuild build) {
        SBuildType buildType = build.getBuildType();
        if (buildType == null) {
            return null;
        }
        for (SBuildFeatureDescriptor feature : buildType.getBuildFeatures()) {
            if (feature.getType().equals(Constants.BUILD_FEATURE_TYPE)) {
                return feature;
            }
        }
        return null;
    }

    private void showTestDetails(final String sessionId, final Map<String, Object> model, final SBuild build) {
        SBuildFeatureDescriptor tbBuildFeature = getTBBuildFeature(build);
        if (tbBuildFeature == null) {
            return;
        }
        String key = tbBuildFeature.getParameters().get(Constants.TB_KEY);
        String secret = tbBuildFeature.getParameters().get(Constants.TB_SECRET);
        try {
            TestingbotREST testingbotREST = new TestingbotREST(key, secret);
            TestingbotTest test = testingbotREST.getTest(sessionId);
            if (test != null) {
                model.put("testUrl", "https://testingbot.com/mini/" + urlEncode(test.getSessionId())
                        + "?ref=teamcity&auth=" + urlEncode(testingbotREST.getAuthenticationHash(test.getSessionId())));
            } else {
                model.put("error", "Could not find a TestingBot test for this session");
            }
        } catch (Exception e) {
            Loggers.SERVER.warn("TestingBot: failed to fetch test details: " + e.getMessage());
            model.put("error", "Could not fetch test details from TestingBot");
        }
    }

    private void showTestOverview(final Map<String, Object> model, final HttpServletRequest request, final SBuild build) {
        SBuildFeatureDescriptor tbBuildFeature = getTBBuildFeature(build);
        if (tbBuildFeature == null) {
            return;
        }
        String key = tbBuildFeature.getParameters().get(Constants.TB_KEY);
        String secret = tbBuildFeature.getParameters().get(Constants.TB_SECRET);
        String buildNumber = build.getBuildTypeExternalId() + build.getBuildNumber();
        // Rebuild the tab URL from known values instead of echoing the raw query string (XSS)
        model.put("tabUrl", request.getRequestURI() + "?buildId=" + build.getBuildId()
                + "&buildTypeId=" + urlEncode(build.getBuildTypeExternalId()) + "&tab=testingbot-results");
        try {
            TestingbotREST testingbotREST = new TestingbotREST(key, secret);
            TestingbotTestBuildCollection collection = testingbotREST.getTestsForBuild(buildNumber);
            Collection<TestingbotTest> tests = collection == null ? null : collection.getData();
            model.put("tests", toRows(tests));
            model.put("buildName", buildNameOf(tests));
        } catch (Exception e) {
            Loggers.SERVER.warn("TestingBot: failed to fetch tests for build " + buildNumber + ": " + e.getMessage());
            model.put("tests", Collections.emptyList());
            model.put("error", "Could not fetch test results from TestingBot");
        }
    }

    @Override
    protected boolean isAvailable(@NotNull HttpServletRequest request, @NotNull SBuild build) {
        return getTBBuildFeature(build) != null && super.isAvailable(request, build);
    }

    private static List<TestResultRow> toRows(Collection<TestingbotTest> tests) {
        if (tests == null) {
            return Collections.emptyList();
        }
        List<TestResultRow> rows = new ArrayList<>(tests.size());
        for (TestingbotTest test : tests) {
            rows.add(TestResultRow.from(test));
        }
        return rows;
    }

    /**
     * The TestingBot build these tests are grouped under. All tests in a build
     * share it, so the first non-empty value wins.
     */
    private static String buildNameOf(Collection<TestingbotTest> tests) {
        if (tests == null) {
            return "";
        }
        for (TestingbotTest test : tests) {
            String build = test.getBuild();
            if (build != null && !build.trim().isEmpty()) {
                return build.trim();
            }
        }
        return "";
    }

    private static String urlEncode(String value) {
        try {
            return URLEncoder.encode(value == null ? "" : value, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}
