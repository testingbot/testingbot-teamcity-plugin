plugins {
    id("io.github.rodm.teamcity-agent")
}

dependencies {
    implementation(project(":testingbot-teamcity-common"))
    // Launched as a separate process, never loaded into the agent JVM
    runtimeOnly("com.testingbot:TestingBotTunnel:4.0")
    provided("org.jetbrains.teamcity:agent-api:${property("teamcityVersion")}")
}

// Resolves the same tunnel jar that gets packaged, so the test can launch the
// real thing rather than a stand-in.
val tunnelJar: Configuration by configurations.creating

dependencies {
    tunnelJar("com.testingbot:TestingBotTunnel:4.0")
    testImplementation("org.jetbrains.teamcity:agent-api:${property("teamcityVersion")}")
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.mockito:mockito-core:5.23.0")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    systemProperty("testingbot.tunnel.classpath", tunnelJar.asPath)
}

teamcity {
    version = property("teamcityVersion") as String

    agent {
        descriptor {
            pluginDeployment {
                useSeparateClassloader = true
            }
        }
    }
}
