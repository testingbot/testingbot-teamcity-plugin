plugins {
    id("io.github.rodm.teamcity-server")
}

dependencies {
    implementation(project(":testingbot-teamcity-common"))
    implementation("com.testingbot:testingbotrest:1.0.10") {
        // testingbotrest wrongly declares junit as a compile dependency
        exclude(group = "junit")
        exclude(group = "org.hamcrest")
    }
    provided("org.jetbrains.teamcity:server-api:${property("teamcityVersion")}")
    provided("org.jetbrains.teamcity:server-web-api:${property("teamcityVersion")}")
    agent(project(path = ":testingbot-teamcity-agent", configuration = "plugin"))

    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.mockito:mockito-core:5.14.2")
    testImplementation("org.jetbrains.teamcity:server-api:${property("teamcityVersion")}")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

teamcity {
    version = property("teamcityVersion") as String

    server {
        archiveName = "testingbot-teamcity-${project.version}.zip"

        descriptor {
            name = "testingbot-teamcity"
            displayName = "TestingBot"
            version = project.version as String
            description = "This plugin allows you to integrate your automated tests with TestingBot."
            downloadUrl = "https://github.com/testingbot/testingbot-teamcity-plugin/releases"
            email = "info@testingbot.com"
            vendorName = "TestingBot"
            vendorUrl = "https://testingbot.com"
            vendorLogo = "https://testingbot.com/assets/logo-head.png"
            useSeparateClassloader = true
            // 2024.12. The plugin is compiled against that API and ships Java 11
            // bytecode, so older servers must not be offered this version.
            minimumBuild = "174331"
        }

        publish {
            token = (findProperty("marketplaceToken") as String?) ?: System.getenv("JETBRAINS_MARKETPLACE_TOKEN")
            channels = listOf("default")
        }
    }
}
