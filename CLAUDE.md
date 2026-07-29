# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

TeamCity plugin (2024.12+) that integrates TestingBot (cloud Selenium/browser testing) with TeamCity builds. It manages the TestingBot Tunnel lifecycle on build agents and displays TestingBot test results (videos, screenshots, logs) in the TeamCity server UI.

## Build Commands

Requires JDK 17 (compiles to Java 11 bytecode via `options.release`).

```bash
./gradlew build          # Build everything + run tests; plugin zip lands in testingbot-teamcity-server/build/distributions/
./gradlew test           # Run unit tests only
./gradlew test --tests 'com.testingbot.teamcity.plugin.SessionIdParserTest'   # Single test class
./gradlew publishPlugin  # Publish to JetBrains Marketplace (needs JETBRAINS_MARKETPLACE_TOKEN)
```

TeamCity SDK dependencies come from `https://download.jetbrains.com/teamcity-repository` (version pinned by `teamcityVersion` in `gradle.properties`) and are `provided` scope — never bundle them. Releases are cut by pushing a `v*` tag; `.github/workflows/release.yml` builds, attests provenance (OIDC), creates a GitHub Release, and publishes to the Marketplace.

## Architecture

Three Gradle modules using the `io.github.rodm.teamcity-*` plugins, which generate the `teamcity-plugin.xml` descriptors (from the `teamcity {}` DSL in each build file) and assemble the final zip (server zip with the agent zip nested under `agent/`):

- **testingbot-teamcity-common** — `Constants` (parameter keys, build feature type ID `testingbot-tests`) and `SessionIdParser`, the single place that extracts `TestingBotSessionID=<id>` markers from build output. Deliberately has no TeamCity API dependencies; shared by server and agent.
- **testingbot-teamcity-server** — Beans wired via Spring in `src/main/resources/META-INF/build-server-plugin-testingbot-teamcity.xml` (constructor autowiring — changing a bean's constructor needs no XML edit):
  - `TestingBotBuildFeature` — the "TestingBot" build feature; settings form is `buildServerResources/settings.jsp`; `getParametersProcessor()` validates key/secret.
  - `TestingBotServerAdapter` — on `buildFinished`, scans the build log for session IDs, merges them into the build's tags, and pushes build number/status to the TestingBot REST API (`testingbotrest`).
  - `TestResultsTab` — "TestingBot" build results tab (`logTab.jsp`); `TestResultsLink` — link block on test-details pages (`testResultsLink.jsp`).
- **testingbot-teamcity-agent** — `TestingBotTunnel` (an `AgentLifeCycleAdapter`): on build start exports `TB_KEY`/`TB_SECRET`/`BUILD_ID` env vars and optionally starts the TestingBot Tunnel; stops it on build finish. Tunnels are tracked per build ID. `TunnelProcess` launches the tunnel as a **separate process** (`java -cp <plugin lib>/* com.testingbot.tunnel.App`) — see the invariant below — waits for its `--readyfile`, and streams its output into the build log.

## Why the tunnel runs out of process

`com.testingbot.tunnel.App` calls `System.exit()` on failure and installs shutdown hooks — it is built to be a CLI, not a library. Running it in-process previously killed the whole build agent JVM whenever the tunnel failed to start (e.g. bad credentials), hanging the build and leaving the agent unregistered until restarted. A try/catch cannot prevent this, because `System.exit()` does not throw. **Do not "simplify" `TunnelProcess` back to `new App().boot()`.** `TunnelProcessTest` guards this: if it regresses, the test JVM dies rather than merely failing.

Credentials are passed to the subprocess via the `TESTINGBOT_KEY`/`TESTINGBOT_SECRET` environment variables, never as command line arguments, so the secret does not appear in the process list.

## Security invariants

- `TB_SECRET` must always be registered with `runningBuild.getPasswordReplacer()` before being exported to the environment, so TeamCity scrambles it in build logs.
- Never log build-log lines or credentials on the server side.
- All values rendered in the JSPs that originate from the TestingBot API or from build output (test names, session IDs, URLs) must go through `<c:out>`/`fn:escapeXml` — the raw-EL XSS bugs fixed in the 2.0 modernization must not be reintroduced.

## Key Integration Contract

Tests report their WebDriver session to TeamCity by printing `TestingBotSessionID=<session_id>` to build output. `SessionIdParser` in common is the only parser of this marker — keep it that way.
