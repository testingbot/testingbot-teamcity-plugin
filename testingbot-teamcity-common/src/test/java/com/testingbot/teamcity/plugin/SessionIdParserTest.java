package com.testingbot.teamcity.plugin;

import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SessionIdParserTest {

    @Test
    void parsesSessionIdAtEndOfLine() {
        assertEquals(List.of("abc123def"), SessionIdParser.parse("TestingBotSessionID=abc123def"));
    }

    @Test
    void parsesSessionIdWithTrailingText() {
        assertEquals(List.of("abc123def"), SessionIdParser.parse("TestingBotSessionID=abc123def job-name=my-test"));
    }

    @Test
    void parsesSessionIdMidLine() {
        assertEquals(List.of("f3a-b12"), SessionIdParser.parse("[out] TestingBotSessionID=f3a-b12 done"));
    }

    @Test
    void parsesMultipleSessionIds() {
        assertEquals(List.of("one1", "two2"),
                SessionIdParser.parse("TestingBotSessionID=one1\nTestingBotSessionID=two2"));
    }

    @Test
    void isCaseInsensitive() {
        assertEquals(List.of("abc"), SessionIdParser.parse("testingbotsessionid=abc"));
    }

    @Test
    void ignoresNullLiteral() {
        assertTrue(SessionIdParser.parse("TestingBotSessionID=null").isEmpty());
    }

    @Test
    void handlesAbsentMarkerAndEmptyInput() {
        assertTrue(SessionIdParser.parse("no marker here").isEmpty());
        assertTrue(SessionIdParser.parse("").isEmpty());
        assertTrue(SessionIdParser.parse(null).isEmpty());
    }

    @Test
    void parseFirstReturnsFirstIdOrNull() {
        assertEquals("one1", SessionIdParser.parseFirst("TestingBotSessionID=one1 TestingBotSessionID=two2"));
        assertNull(SessionIdParser.parseFirst("nothing"));
    }
}
