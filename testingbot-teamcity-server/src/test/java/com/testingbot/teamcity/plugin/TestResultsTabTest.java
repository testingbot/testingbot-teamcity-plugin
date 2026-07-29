package com.testingbot.teamcity.plugin;

import com.testingbot.models.TestingbotTest;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TestResultsTabTest {

    private static TestingbotTest test(String name, String browser, String os, String build) {
        TestingbotTest test = new TestingbotTest();
        test.setName(name);
        test.setBrowser(browser);
        test.setOs(os);
        test.setBuild(build);
        return test;
    }

    @Test
    void toRows_shouldConvertEveryTest() {
        List<TestResultRow> rows = TestResultsTab.toRows(Arrays.asList(
                test("LoginTest", "chrome", "Windows 11", "Build1"),
                test("CheckoutTest", "safari", "iOS 18", "Build1")));

        assertEquals(2, rows.size());
        assertEquals("chrome.svg", rows.get(0).getIcon());
        assertEquals("iphone.png", rows.get(1).getIcon());
    }

    @Test
    void toRows_shouldTolerateAMissingCollection() {
        assertTrue(TestResultsTab.toRows(null).isEmpty());
        assertTrue(TestResultsTab.toRows(Collections.emptyList()).isEmpty());
    }

    @Test
    void buildNameOf_shouldReturnTheSharedBuild() {
        assertEquals("MyProject_Build42", TestResultsTab.buildNameOf(Arrays.asList(
                test("a", "chrome", "Windows 11", "MyProject_Build42"),
                test("b", "chrome", "Windows 11", "MyProject_Build42"))));
    }

    @Test
    void buildNameOf_shouldSkipTestsWithoutOne() {
        assertEquals("MyProject_Build42", TestResultsTab.buildNameOf(Arrays.asList(
                test("a", "chrome", "Windows 11", null),
                test("b", "chrome", "Windows 11", "   "),
                test("c", "chrome", "Windows 11", "MyProject_Build42"))));
    }

    @Test
    void buildNameOf_shouldBeEmptyWhenThereIsNone() {
        assertEquals("", TestResultsTab.buildNameOf(null));
        assertEquals("", TestResultsTab.buildNameOf(Collections.emptyList()));
        assertEquals("", TestResultsTab.buildNameOf(
                Collections.singletonList(test("a", "chrome", "Windows 11", null))));
    }
}
