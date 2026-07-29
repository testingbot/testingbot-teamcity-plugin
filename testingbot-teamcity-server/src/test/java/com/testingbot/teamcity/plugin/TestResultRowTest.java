package com.testingbot.teamcity.plugin;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TestResultRowTest {

    @Test
    void iconFor_shouldMapKnownBrowsers() {
        assertEquals("chrome.svg", TestResultRow.iconFor("chrome", "Windows 11"));
        assertEquals("chrome.svg", TestResultRow.iconFor("googlechrome", "Windows 11"));
        assertEquals("firefox.svg", TestResultRow.iconFor("firefox", "Linux"));
        assertEquals("firefox.svg", TestResultRow.iconFor("firefox-unbranded", "Linux"));
        assertEquals("safari.svg", TestResultRow.iconFor("safari", "macOS Sequoia"));
        assertEquals("edge.svg", TestResultRow.iconFor("microsoftedge", "Windows 11"));
        assertEquals("ie.png", TestResultRow.iconFor("iexplore", "Windows 10"));
        assertEquals("opera.svg", TestResultRow.iconFor("opera", "Windows 11"));
        assertEquals("samsung.svg", TestResultRow.iconFor("samsung", null));
        assertEquals("electron.svg", TestResultRow.iconFor("electron", "Windows 11"));
    }

    @Test
    void iconFor_shouldPreferTheDeviceIconOnMobilePlatforms() {
        // safari on iOS is an iPhone, not a desktop Safari
        assertEquals("iphone.png", TestResultRow.iconFor("safari", "iOS"));
        assertEquals("iphone.png", TestResultRow.iconFor("safari", "iPad 15.2"));
        assertEquals("android.svg", TestResultRow.iconFor("chrome", "Android 14"));
        // Samsung Internet only exists on Android, so the device icon wins there too
        assertEquals("android.svg", TestResultRow.iconFor("samsung", "Android 14"));
    }

    @Test
    void iconFor_shouldFallBackForUnknownOrMissingBrowsers() {
        assertEquals("browser.png", TestResultRow.iconFor("some-new-browser", "Windows 11"));
        assertEquals("browser.png", TestResultRow.iconFor(null, null));
    }

    @Test
    void environmentLabel_shouldReadNaturally() {
        assertEquals("Chrome 131 on Windows 11",
                TestResultRow.environmentLabel("chrome", "131", "Windows 11"));
        assertEquals("Internet Explorer 11 on Windows 10",
                TestResultRow.environmentLabel("iexplore", "11", "Windows 10"));
        assertEquals("Safari on macOS Sequoia",
                TestResultRow.environmentLabel("safari", null, "macOS Sequoia"));
        assertEquals("Chrome 131",
                TestResultRow.environmentLabel("chrome", "131", null));
    }

    @Test
    void formatDuration_shouldBeHumanReadable() {
        assertEquals("", TestResultRow.formatDuration(0));
        assertEquals("", TestResultRow.formatDuration(-1));
        assertEquals("45s", TestResultRow.formatDuration(45));
        assertEquals("1m", TestResultRow.formatDuration(60));
        assertEquals("1m 35s", TestResultRow.formatDuration(95));
        assertEquals("12m 5s", TestResultRow.formatDuration(725));
    }
}
