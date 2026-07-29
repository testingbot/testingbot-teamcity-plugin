package com.testingbot.teamcity.plugin;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import jetbrains.buildServer.serverSide.InvalidProperty;
import jetbrains.buildServer.web.openapi.PluginDescriptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TestingBotBuildFeatureTest {

    private TestingBotBuildFeature feature;

    @BeforeEach
    void setUp() {
        PluginDescriptor descriptor = (PluginDescriptor) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{PluginDescriptor.class},
                (proxy, method, args) -> "getPluginResourcesPath".equals(method.getName()) ? args[0] : null);
        feature = new TestingBotBuildFeature(descriptor);
    }

    @Test
    void rejectsMissingKeyAndSecret() {
        Collection<InvalidProperty> invalid = feature.getParametersProcessor(null).process(new HashMap<>());
        assertEquals(2, invalid.size());
    }

    @Test
    void rejectsBlankValues() {
        Map<String, String> properties = new HashMap<>();
        properties.put(Constants.TB_KEY, "   ");
        properties.put(Constants.TB_SECRET, "");
        Collection<InvalidProperty> invalid = feature.getParametersProcessor(null).process(properties);
        assertEquals(2, invalid.size());
    }

    @Test
    void acceptsValidProperties() {
        Map<String, String> properties = new HashMap<>();
        properties.put(Constants.TB_KEY, "my-key");
        properties.put(Constants.TB_SECRET, "my-secret");
        assertTrue(feature.getParametersProcessor(null).process(properties).isEmpty());
    }

    @Test
    void describeParametersNeverEchoesSecret() {
        Map<String, String> properties = new HashMap<>();
        properties.put(Constants.TB_KEY, "my-key");
        properties.put(Constants.TB_SECRET, "my-secret");
        properties.put(Constants.TB_TUNNEL, "true");
        String description = feature.describeParameters(properties);
        assertTrue(description.contains("my-key"));
        assertTrue(description.contains("Tunnel enabled"));
        assertTrue(!description.contains("my-secret"));
    }

    @Test
    void describeParametersAsksForCredentialsWhenMissing() {
        String description = feature.describeParameters(new HashMap<>());
        assertTrue(description.contains("fill in"));
    }
}
