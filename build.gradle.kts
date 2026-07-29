plugins {
    id("io.github.rodm.teamcity-server") version "1.5.6" apply false
    id("io.github.rodm.teamcity-agent") version "1.5.6" apply false
}

allprojects {
    group = "com.testingbot.teamcity.plugin"
    version = (findProperty("pluginVersion") as String?) ?: "2.0-SNAPSHOT"
}

subprojects {
    apply(plugin = "java")

    repositories {
        mavenCentral()
        maven(url = "https://download.jetbrains.com/teamcity-repository")
    }

    configure<JavaPluginExtension> {
        toolchain {
            languageVersion.set(JavaLanguageVersion.of(17))
        }
    }

    tasks.withType<JavaCompile>().configureEach {
        options.release.set(11)
        options.encoding = "UTF-8"
        options.compilerArgs.add("-Xlint:deprecation")
    }

    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
    }

    dependencies {
        "implementation"("commons-lang:commons-lang:2.6")
    }
}
