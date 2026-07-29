package com.testingbot.teamcity.plugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Map;
import jetbrains.buildServer.serverSide.BuildFeature;
import jetbrains.buildServer.serverSide.BuildTypeIdentity;
import jetbrains.buildServer.serverSide.InvalidProperty;
import jetbrains.buildServer.serverSide.PropertiesProcessor;
import jetbrains.buildServer.util.StringUtil;
import jetbrains.buildServer.web.openapi.PluginDescriptor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class TestingBotBuildFeature extends BuildFeature {

    private final PluginDescriptor pluginDescriptor;

    public TestingBotBuildFeature(@NotNull final PluginDescriptor pluginDescriptor) {
        this.pluginDescriptor = pluginDescriptor;
    }

    @NotNull
    @Override
    public String describeParameters(@NotNull Map<String, String> params) {
        if (StringUtil.isEmptyOrSpaces(params.get(Constants.TB_KEY))
                || StringUtil.isEmptyOrSpaces(params.get(Constants.TB_SECRET))) {
            return "Please fill in your TestingBot Key and Secret";
        }
        StringBuilder description = new StringBuilder("Key: ").append(params.get(Constants.TB_KEY));
        if ("true".equalsIgnoreCase(params.get(Constants.TB_TUNNEL))) {
            description.append(", TestingBot Tunnel enabled");
        }
        return description.toString();
    }

    @Nullable
    @Override
    public PropertiesProcessor getParametersProcessor(@NotNull BuildTypeIdentity buildTypeIdentity) {
        return new PropertiesProcessor() {
            @Override
            public Collection<InvalidProperty> process(Map<String, String> properties) {
                Collection<InvalidProperty> invalid = new ArrayList<>();
                if (properties == null) {
                    return invalid;
                }
                if (StringUtil.isEmptyOrSpaces(properties.get(Constants.TB_KEY))) {
                    invalid.add(new InvalidProperty(Constants.TB_KEY, "TestingBot Key is required"));
                }
                if (StringUtil.isEmptyOrSpaces(properties.get(Constants.TB_SECRET))) {
                    invalid.add(new InvalidProperty(Constants.TB_SECRET, "TestingBot Secret is required"));
                }
                return invalid;
            }
        };
    }

    @NotNull
    @Override
    public String getType() {
        return Constants.BUILD_FEATURE_TYPE;
    }

    @NotNull
    @Override
    public String getDisplayName() {
        return "TestingBot";
    }

    @Override
    public String getEditParametersUrl() {
        return pluginDescriptor.getPluginResourcesPath("settings.jsp");
    }

    @Override
    public boolean isMultipleFeaturesPerBuildTypeAllowed() {
        return false;
    }
}
