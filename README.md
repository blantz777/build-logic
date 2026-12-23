# build-logic

Gradle convention plugin `net.blantz.app-conventions`, shared by the cluster's applications: Ai-router,
git-agent, mcpsample, ingest-watcher, Spock and mealie-helper. It is a Gradle *included build*, not
a published artifact: each app pulls it in from its `settings.gradle`.

The reusable libraries (mcp-api, mcpclient, mcpserver, rag-common, cloud-chat, frontend-protocols)
deliberately do **not** use it, so each one still builds from a lone clone.

## What applying it gives an app

| Area | Convention |
|---|---|
| Java | `java` plugin, source/target 27 |
| Version overrides | For the apps' Spring Boot 4.2.0 (every app since 2026-11-21; the Boot 3.5 pins are gone): `tomcat.version` 11.0.29 over Boot's 11.0.27 (the 2026-11-13 Tomcat 11.0.29 security fixes, cluster-build#8; dependency-check doesn't flag 11.0.27 yet, so drop it only once Boot manages 11.0.29+); nothing else — Boot 4.2 already manages Jackson 2 2.21.8 (`jackson-2-bom`, equal to the libraries' `jacksonVersion`) and Log4j 2.26.1. |
| Formatting | Spotless with google-java-format and `removeUnusedImports`; `compileJava` depends on `spotlessApply`, so sources are formatted on every build |
| Error Prone | Error Prone 2.53.0 (`net.ltgt.errorprone` 5.2.0) on every compile, main and test. Errors: its default error checks plus `DefaultCharset`, `StringCaseLocaleUsage`, `JavaTimeDefaultTimeZone`, `FutureReturnValueIgnored` (write `var _ = executor.schedule…(…)` for fire-and-forget), `EmptyCatch`, `UnusedVariable`, `DirectInvocationOnMock`, `IdentityHashMapUsage`; `StringConcatToTextBlock` is off. NullAway 0.14.4 (JSpecify 1.0.1 annotations) is an error on `net.blantz` main code (since 2026-12-04; mark legitimate nulls `@Nullable`) and is off in tests. The libraries carry the same block in their own build files |
| PMD | 7.29.0 with the shared ruleset `src/main/resources/blantz-pmd-ruleset.xml` (bundled into the plugin); `pmdMain` runs after `test`, `pmdTest` is off |
| Tests | JUnit Platform; `test` is finalized by `jacocoTestReport` (XML + HTML) |
| Coverage | `jacocoTestCoverageVerification` with LINE and BRANCH covered ratio ≥ `coverageMinimum`, wired into `check` while `coverageGate` is on |
| Mutation testing | PIT 1.30.2 (`info.solidsoft.pitest` 1.19.0, JUnit plugin 1.2.3, `STRONGER` mutators) on `net.blantz.*`: `./gradlew pitest` writes `build/reports/pitest` (`mutations.xml`, `index.html`). Never part of `check`; cluster-build#29's weekly job runs it. PIT's JVMs get the test task's `-D`/`--` flags (without ByteBuddy's experimental flag, Mockito fails on Java 27 under PIT only). Not mutated: `*Application`, the generated `net.blantz.metrics.*`, Lombok's `@Generated` members; not run: `*LiveTest`. Every run is full: PIT 1.30 moved incremental history to ArcMutate's commercial plugin. 2026-11-29 on defiant: mealie-helper 41 s, ingest-watcher 9 min, Ai-router 19 min |
| Architecture rules | ArchUnit 1.5.1: a generated test, `net.blantz.archrules.ArchitectureRulesTest`, checks the app's own main classes in every `test` run: no package cycles (between second-level packages), no field injection, no `java.util.logging` or Joda-Time, no `System.out`/`err`, no direct `System.getenv`. Every rule is frozen: the violations present when it arrived are listed in the app's committed `src/test/resources/archunit_store`, only new ones fail, and a fixed one drops out of the store (commit it). Opt out per rule with `archRulesSkipped` (Ai-router and git-agent skip `noCycles`: 842 and hundreds of cycles). Not run by PIT |
| Dependency analysis | `com.autonomousapps.dependency-analysis` 3.21.0: `./gradlew buildHealth` reads the bytecode and writes `build/reports/dependency-analysis/build-health-report.txt`. `check` runs it and fails on an unused dependency; Spring Boot starters and the jars Boot uses only at runtime (auto-configuration: Prometheus registry, OTel tracing bridge and exporter, `spring-boot-jackson2`) and ArchUnit's JUnit engine are never counted as unused. A dependency on the wrong configuration (say `runtimeOnly` would do) is a warning in the report; "declare this transitive dependency directly" is off |
| Version info | `appInfo` writes `META-INF/build-info.properties` (name, version, build time) and `git.properties` (branch, commit, commit time, dirty) into the boot jar only, so `/actuator/info` reports what's running without making tests rerun; the router's dashboard shows it |
| Container image | Jib 3.5.6 (`com.google.cloud.tools.jib`; cluster-build#56): `./gradlew jib` builds the app's image and pushes it to `synology.blantz.net:3443/ai/<project name>`, with no Dockerfile and no Docker on the machine that builds. Never part of `check`. Platforms `linux/amd64` and `linux/arm64` (`containerPlatforms`); base image Eclipse Temurin's Java 27 runtime on Ubuntu 26.04, pinned by digest (`containerBaseImage`; a base image in our own registry, such as `ai/java-media` with ffmpeg for music-maker, is pulled with the same login and exists for `amd64` only, so that app sets `containerPlatforms = ['amd64']`); tags: the commit's short id and `latest`, or only `<commit>-dirty` from a work tree with uncommitted changes, so `latest` is always a commit; runs as uid 1001 (the container hosts' `ai`); JVM flags from `containerJvmFlags` (default `-XX:+ExitOnOutOfMemoryError`; set the app's heap ceiling there, as in its `run.sh`). The image holds the classes, resources (the page too) and libraries, not the boot jar, plus the `appInfo` files, so `/actuator/info` and `app_build_info` report the build as the jar's do. The main class is the one with `@SpringBootApplication`, found in the sources: Jib 3.5.6 can't read Java 27 class files to find it. Login: `forgejoMavenUser` / `forgejoMavenToken`, as for Maven. `./gradlew jibBuildTar -Djib.from.platforms=linux/amd64` writes `build/jib-image.tar` instead of pushing |
| Metrics | An app with `spring-boot-starter-actuator` also gets `micrometer-registry-prometheus` and a generated auto-configuration (`net.blantz.metrics.BuildInfoMetrics`, and since phase G `ActuatorSpans`, which keeps /actuator requests out of the exported traces; both kept out of coverage and PMD) reporting `app_build_info{commit, dirty, built} = 1` from the files above. The app lists `prometheus` in `management.endpoints.web.exposure.include`; Prometheus on mini3 adds the `application` and `host` labels (cluster-build `ops/monitoring`, Ai-router#1) |
| Traces | The same apps get Micrometer Tracing on OpenTelemetry with the OTLP exporter (`spring-boot-micrometer-tracing-opentelemetry`, `micrometer-tracing-bridge-otel`, `opentelemetry-exporter-otlp`; not Boot's OpenTelemetry starter, whose OTLP metrics registry would push to localhost). Spans go to Tempo on the Synology only where `management.opentelemetry.tracing.export.otlp.endpoint` is set: cluster-build's `config/cluster.properties` sets it and the sampling rate for every app that imports it. Log lines carry `[traceId-spanId]` (Ai-router#1 phase G) |

## net.blantz.frontend-conventions

For an app with a React `frontend/` (Spock, mealie-helper; applied next to `net.blantz.app-conventions`):
the Gradle Node plugin (`com.github.node-gradle.node` 7.1.0) downloads Node 26.13.1 once into
`~/.gradle/nodejs`, and `npmInstall` (`npm ci`), `npmTest` (part of `check`) and `npmBuild` (into
`build/frontend/static`, packed into the jar) run with it. No build depends on nvm, PATH or the shell
that started the Gradle daemon (2026-11-15: a daemon started without nvm's PATH failed every npm
task). `-PskipFrontend` skips all three. To change Node, edit `nodeVersion` in the plugin.

`nodeSetup` is skipped whenever that shared install is already whole (`bin/node` runs and npm's
`npm-cli.js` is there). The folder is one copy for every repo and CI's copies, and `nodeSetup` clears
it before unpacking; after any change to build-logic every app's `nodeSetup` is out of date at
once, and in one parallel build of all the apps they cleared it under each other and under npm
("A problem occurred starting process …/bin/node", exit value 137; 2026-12-03 and 2026-12-17).
After changing `nodeVersion`, build one app alone first, so the new folder is unpacked once.

## Using it

```groovy
// settings.gradle
pluginManagement {
    includeBuild '../build-logic'
}

// build.gradle
plugins {
    id 'org.springframework.boot' version '4.2.0'
    id 'io.spring.dependency-management' version '1.1.7'
    id 'net.blantz.app-conventions'
}

appConventions {
    coverageExcludes = ['**/MyApplication.class']   // class-file patterns left out of coverage
    // coverageMinimum = 0.95                        // LINE and BRANCH (default 0.95)
    // coverageGate = false                          // keep the report, drop the gate from check
    // mutationExcludes = ['net.blantz.app.Glue']     // PIT: class names (globs) not mutated
    // mutationExcludedTests = ['*LiveTest', '*TimingTest']  // PIT: tests not run (slow timing tests)
    // mutationThreads = 4
}
```

## Spring Boot 4 and Jackson

The apps are on Spring Boot 4.2.0 (Spring Framework 7.1, Tomcat 11 / Servlet 6.1). Boot 4 defaults to
Jackson 3 (`tools.jackson.*`), but the cluster's code, the libraries' public APIs (`JsonNode`,
`ObjectNode`) and LangChain4j are Jackson 2 (`com.fasterxml.jackson.*`). **Decision: keep Jackson 2
everywhere in our code and have Spring use Jackson 2 wherever it touches our JSON.** Boot 4.2 still
supports this (`spring-boot-jackson2`, deprecated but present):

- An app whose Spring MVC reads or writes Jackson 2 types (`@RequestBody JsonNode`,
  `ResponseEntity<ObjectNode>`, e.g. through frontend-protocols), or that injects a Jackson 2
  `ObjectMapper` bean, adds `implementation 'org.springframework.boot:spring-boot-jackson2'` and sets
  `spring.http.converters.preferred-json-mapper=jackson2`. Without them a Jackson 2 `ObjectMapper`
  bean doesn't exist and MVC binds JSON with Jackson 3.
- Jackson 3 stays on the classpath (the web starters pull it in; Boot uses it internally, e.g. for
  actuator); don't use it in our code.
- Never set `ext['jackson-bom.version']`: in Boot 4 it is the Jackson 3 BOM. Jackson 2 is
  `jackson-2-bom.version`, which Boot 4.2 already manages at 2.21.8.

Other Boot 4 changes the apps meet: `spring-boot-starter-web` → `spring-boot-starter-webmvc`;
`@MockBean`/`@SpyBean` → `@MockitoBean`/`@MockitoSpyBean`; `@AutoConfigureMockMvc` and the web test
slices need `spring-boot-starter-webmvc-test` (others: `spring-boot-starter-<module>-test`);
`TestRestTemplate` is deprecated for removal, so `@SpringBootTest(webEnvironment = RANDOM_PORT)` tests
use Spring's `RestTestClient` with `@AutoConfigureRestTestClient` (also in
`spring-boot-starter-webmvc-test`); JUnit 6
(a pinned `junit-platform-launcher` must be 6.x); Logback 1.6; Spring's `SseEmitter` now writes
`data: ` (with a space) and still `event:`.

The coverage class directories are resolved lazily, when the JaCoCo tasks run, so the
`appConventions` block can come anywhere in the app's build file.

## Files

| Path | What it is |
|---|---|
| `src/main/groovy/net.blantz.app-conventions.gradle` | The precompiled script plugin |
| `src/main/groovy/AppConventionsExtension.groovy` | The `appConventions { }` extension: `coverageGate`, `coverageMinimum`, `coverageExcludes`, `mutationExcludes`, `mutationExcludedTests`, `mutationThreads` |
| `src/main/resources/blantz-pmd-ruleset.xml` | The PMD ruleset every app is checked against |
| `build.gradle` | `groovy-gradle-plugin`; depends on the Spotless Gradle plugin (8.10.4) |

## Changing it

A change here affects every app, so check them all through the umbrella build:

```bash
cd ~/git/ai/cluster-build && ./gradlew checkAll
```

## Licence

This project is licensed under the GNU General Public License, version 3 or later (GPL-3.0-or-later). See [LICENSE](LICENSE).
