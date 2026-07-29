package com.testingbot.teamcity.plugin;

import com.testingbot.models.TestingbotTest;
import com.testingbot.testingbotrest.TestingbotREST;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;
import jetbrains.buildServer.log.Loggers;
import jetbrains.buildServer.serverSide.BuildServerAdapter;
import jetbrains.buildServer.serverSide.SBuildFeatureDescriptor;
import jetbrains.buildServer.serverSide.SBuildServer;
import jetbrains.buildServer.serverSide.SBuildType;
import jetbrains.buildServer.serverSide.SRunningBuild;
import jetbrains.buildServer.serverSide.buildLog.LogMessage;
import jetbrains.buildServer.util.StringUtil;

public class TestingBotServerAdapter extends BuildServerAdapter {

    private final SBuildServer sBuildServer;

    public TestingBotServerAdapter(SBuildServer sBuildServer) {
        this.sBuildServer = sBuildServer;
    }

    public void register() {
        sBuildServer.addListener(this);
    }

    @Override
    public void buildFinished(SRunningBuild build) {
        SBuildFeatureDescriptor feature = getTBBuildFeature(build);
        if (feature == null) {
            return;
        }

        Set<String> sessionIds = new LinkedHashSet<>();
        Iterator<LogMessage> iterator = build.getBuildLog().getMessagesIterator();
        while (iterator.hasNext()) {
            LogMessage logMessage = iterator.next();
            sessionIds.addAll(SessionIdParser.parse(logMessage.getText()));
        }

        if (sessionIds.isEmpty()) {
            return;
        }
        Loggers.SERVER.debug("TestingBot: found " + sessionIds.size() + " session(s) in build " + build.getBuildId());

        for (String sessionId : sessionIds) {
            sendBuildNumber(build, feature, sessionId);
        }

        // Merge session IDs into the existing tags instead of replacing them
        Set<String> tags = new LinkedHashSet<>(build.getTags());
        if (tags.addAll(sessionIds)) {
            build.setTags(new ArrayList<>(tags));
        }
    }

    private SBuildFeatureDescriptor getTBBuildFeature(SRunningBuild build) {
        SBuildType buildType = build.getBuildType();
        if (buildType == null) {
            return null;
        }
        for (SBuildFeatureDescriptor feature : buildType.getBuildFeatures()) {
            if (feature.getType().equals(Constants.BUILD_FEATURE_TYPE)) {
                if (StringUtil.isEmptyOrSpaces(feature.getParameters().get(Constants.TB_KEY))
                        || StringUtil.isEmptyOrSpaces(feature.getParameters().get(Constants.TB_SECRET))) {
                    return null;
                }
                return feature;
            }
        }
        return null;
    }

    TestingbotREST createRestClient(String key, String secret) {
        return new TestingbotREST(key, secret);
    }

    private void sendBuildNumber(SRunningBuild build, SBuildFeatureDescriptor feature, String sessionId) {
        try {
            TestingbotREST testingbotREST = createRestClient(
                    feature.getParameters().get(Constants.TB_KEY),
                    feature.getParameters().get(Constants.TB_SECRET));
            TestingbotTest test = testingbotREST.getTest(sessionId);
            if (test == null) {
                Loggers.SERVER.warn("TestingBot: no test found for session " + sessionId);
                return;
            }
            test.setBuild(build.getBuildTypeExternalId() + build.getBuildNumber());
            if (!test.isSuccess()) {
                test.setSuccess(build.getStatusDescriptor().getStatus().isSuccessful());
            }
            testingbotREST.updateTest(test);
        } catch (Exception e) {
            Loggers.SERVER.warn("TestingBot: failed to update test " + sessionId + ": " + e.getMessage());
        }
    }
}
