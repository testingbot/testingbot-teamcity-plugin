package com.testingbot.teamcity.plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Extracts TestingBot session IDs from build output. Tests report their
 * WebDriver session by printing a line containing "TestingBotSessionID=&lt;id&gt;".
 */
public final class SessionIdParser {

    public static final String SESSION_ID_MARKER = "TestingBotSessionID";

    private static final Pattern SESSION_ID_PATTERN =
            Pattern.compile(SESSION_ID_MARKER + "=([A-Za-z0-9\\-_]+)", Pattern.CASE_INSENSITIVE);

    private SessionIdParser() {
    }

    public static List<String> parse(String text) {
        List<String> sessionIds = new ArrayList<>();
        if (text == null || text.isEmpty() || !text.toLowerCase().contains(SESSION_ID_MARKER.toLowerCase())) {
            return sessionIds;
        }
        Matcher matcher = SESSION_ID_PATTERN.matcher(text);
        while (matcher.find()) {
            String sessionId = matcher.group(1);
            if (!"null".equalsIgnoreCase(sessionId)) {
                sessionIds.add(sessionId);
            }
        }
        return sessionIds;
    }

    public static String parseFirst(String text) {
        List<String> sessionIds = parse(text);
        return sessionIds.isEmpty() ? null : sessionIds.get(0);
    }
}
