# build-logic

Gradle convention plugin `lantz.app-conventions`, shared by the cluster's applications: Ai-router,
git-agent, mcpsample, ingest-watcher, Spock and mealie-helper. It is a Gradle *included build*, not
a published artifact: each app pulls it in from its `settings.gradle`.

The reusable libraries (mcp-api, mcpclient, mcpserver, rag-common, cloud-chat, frontend-protocols)
deliberately do **not** use it, so each one still builds from a lone clone.

## What applying it gives an app

| Area | Convention |
|---|---|
| Java | `java` plugin, source/target 27 |
| Jackson | `jackson-bom.version` 2.21.8, overriding Spring Boot 3.5.16's 2.21.4 (2026-10 DoS advisories); keep it equal to the libraries' `jacksonVersion` |
| Tomcat | `tomcat.version` 10.1.62, overriding Spring Boot 3.5.16's 10.1.55 (eleven 2026 Tomcat advisories, cluster-build#8); drop it once Boot manages 10.1.62 or later |
| Formatting | Spotless with google-java-format and `removeUnusedImports`; `compileJava` depends on `spotlessApply`, so sources are formatted on every build |
| PMD | 7.29.0 with the shared ruleset `src/main/resources/lantz-pmd-ruleset.xml` (bundled into the plugin); `pmdMain` runs after `test`, `pmdTest` is off |
| Tests | JUnit Platform; `test` is finalized by `jacocoTestReport` (XML + HTML) |
| Coverage | `jacocoTestCoverageVerification` with LINE and BRANCH covered ratio ≥ `coverageMinimum`, wired into `check` while `coverageGate` is on |
| Version info | `appInfo` writes `META-INF/build-info.properties` (name, version, build time) and `git.properties` (branch, commit, commit time, dirty) into the boot jar only, so `/actuator/info` reports what's running without making tests rerun; the router's dashboard shows it |

## lantz.frontend-conventions

For an app with a React `frontend/` (Spock, mealie-helper; applied next to `lantz.app-conventions`):
the Gradle Node plugin (`com.github.node-gradle.node` 7.1.0) downloads Node 26.13.1 once into
`~/.gradle/nodejs`, and `npmInstall` (`npm ci`), `npmTest` (part of `check`) and `npmBuild` (into
`build/frontend/static`, packed into the jar) run with it. No build depends on nvm, PATH or the shell
that started the Gradle daemon (2026-11-15: a daemon started without nvm's PATH failed every npm
task). `-PskipFrontend` skips all three. To change Node, edit `nodeVersion` in the plugin.

## Using it

```groovy
// settings.gradle
pluginManagement {
    includeBuild '../build-logic'
}

// build.gradle
plugins {
    id 'org.springframework.boot' version '3.5.16'
    id 'lantz.app-conventions'
}

appConventions {
    coverageExcludes = ['**/MyApplication.class']   // class-file patterns left out of coverage
    // coverageMinimum = 0.95                        // LINE and BRANCH (default 0.95)
    // coverageGate = false                          // keep the report, drop the gate from check
}
```

The coverage class directories are resolved lazily, when the JaCoCo tasks run, so the
`appConventions` block can come anywhere in the app's build file.

## Files

| Path | What it is |
|---|---|
| `src/main/groovy/lantz.app-conventions.gradle` | The precompiled script plugin |
| `src/main/groovy/AppConventionsExtension.groovy` | The `appConventions { }` extension: `coverageGate`, `coverageMinimum`, `coverageExcludes` |
| `src/main/resources/lantz-pmd-ruleset.xml` | The PMD ruleset every app is checked against |
| `build.gradle` | `groovy-gradle-plugin`; depends on the Spotless Gradle plugin (8.10.4) |

## Changing it

A change here affects every app, so check them all through the umbrella build:

```bash
cd ~/git/ai/cluster-build && ./gradlew checkAll
```
