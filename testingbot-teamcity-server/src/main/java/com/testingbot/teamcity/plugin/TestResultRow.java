package com.testingbot.teamcity.plugin;

import com.testingbot.models.TestingbotTest;
import java.util.Locale;

/**
 * View model for a single row in the TestingBot results tab.
 *
 * Keeps the icon lookup and label formatting out of the JSP, and mirrors the
 * browser/device icon mapping used on testingbot.com.
 */
public class TestResultRow {

    private final String name;
    private final String sessionId;
    private final boolean success;
    private final String environment;
    private final String icon;
    private final String duration;

    private TestResultRow(String name, String sessionId, boolean success,
                          String environment, String icon, String duration) {
        this.name = name;
        this.sessionId = sessionId;
        this.success = success;
        this.environment = environment;
        this.icon = icon;
        this.duration = duration;
    }

    public static TestResultRow from(TestingbotTest test) {
        return new TestResultRow(
                displayName(test),
                test.getSessionId(),
                test.isSuccess(),
                environmentLabel(test.getBrowser(), test.getBrowserVersion(), test.getOs()),
                iconFor(test.getBrowser(), test.getOs()),
                formatDuration(test.getDuration()));
    }

    private static String displayName(TestingbotTest test) {
        String name = test.getName();
        if (name == null || name.trim().isEmpty()) {
            return "Unnamed test";
        }
        return name;
    }

    /**
     * Mirrors browser_image_url_from_name: a device icon when the test ran on a
     * mobile platform, otherwise the browser icon.
     */
    static String iconFor(String browser, String os) {
        String platform = os == null ? "" : os.toLowerCase(Locale.ROOT);
        if (platform.contains("ios") || platform.contains("iphone") || platform.contains("ipad")) {
            return "iphone.png";
        }
        if (platform.contains("android")) {
            return "android.svg";
        }

        String name = browser == null ? "" : browser.toLowerCase(Locale.ROOT).replace(" ", "");
        if ("safari".equals(name)) {
            return "safari.svg";
        } else if ("firefox".equals(name) || "firefox-unbranded".equals(name)) {
            return "firefox.svg";
        } else if ("chrome".equals(name) || "googlechrome".equals(name)) {
            return "chrome.svg";
        } else if ("samsung".equals(name)) {
            return "samsung.svg";
        } else if ("iexplore".equals(name) || "internetexplorer".equals(name)) {
            return "ie.png";
        } else if ("electron".equals(name)) {
            return "electron.svg";
        } else if ("microsoftedge".equals(name) || "edge".equals(name)) {
            return "edge.svg";
        } else if ("opera".equals(name)) {
            return "opera.svg";
        }
        return "browser.png";
    }

    static String environmentLabel(String browser, String version, String os) {
        StringBuilder label = new StringBuilder();
        label.append(prettyBrowser(browser));
        if (version != null && !version.trim().isEmpty()) {
            label.append(' ').append(version.trim());
        }
        if (os != null && !os.trim().isEmpty()) {
            if (label.length() > 0) {
                label.append(" on ");
            }
            label.append(os.trim());
        }
        return label.toString();
    }

    private static String prettyBrowser(String browser) {
        if (browser == null || browser.trim().isEmpty()) {
            return "";
        }
        String name = browser.trim().toLowerCase(Locale.ROOT);
        if ("googlechrome".equals(name) || "chrome".equals(name)) {
            return "Chrome";
        } else if ("microsoftedge".equals(name) || "edge".equals(name)) {
            return "Edge";
        } else if ("iexplore".equals(name) || "internetexplorer".equals(name)) {
            return "Internet Explorer";
        } else if ("firefox".equals(name) || "firefox-unbranded".equals(name)) {
            return "Firefox";
        } else if ("safari".equals(name)) {
            return "Safari";
        } else if ("opera".equals(name)) {
            return "Opera";
        } else if ("samsung".equals(name)) {
            return "Samsung Internet";
        } else if ("electron".equals(name)) {
            return "Electron";
        }
        return browser.trim();
    }

    static String formatDuration(int seconds) {
        if (seconds <= 0) {
            return "";
        }
        if (seconds < 60) {
            return seconds + "s";
        }
        int minutes = seconds / 60;
        int remainder = seconds % 60;
        return remainder == 0 ? minutes + "m" : minutes + "m " + remainder + "s";
    }

    public String getName() {
        return name;
    }

    public String getSessionId() {
        return sessionId;
    }

    public boolean isSuccess() {
        return success;
    }

    public String getEnvironment() {
        return environment;
    }

    public String getIcon() {
        return icon;
    }

    public String getDuration() {
        return duration;
    }
}
