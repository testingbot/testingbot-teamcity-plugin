plugins {
    id("io.github.rodm.teamcity-agent")
}

dependencies {
    implementation(project(":testingbot-teamcity-common"))
    implementation("com.testingbot:TestingBotTunnel:4.0")
    provided("org.jetbrains.teamcity:agent-api:${property("teamcityVersion")}")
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
