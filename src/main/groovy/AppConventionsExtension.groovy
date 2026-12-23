import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property

/** Per-app knobs for the net.blantz.app-conventions plugin. */
abstract class AppConventionsExtension {
    /** Whether `check` enforces the coverage gate (default true). */
    abstract Property<Boolean> getCoverageGate()
    /** Minimum LINE and BRANCH covered ratio (default 0.95). */
    abstract Property<BigDecimal> getCoverageMinimum()
    /** Class-file patterns left out of coverage, e.g. '**' + '/MyApplication.class'. */
    abstract ListProperty<String> getCoverageExcludes()
    /** Class names (globs) PIT leaves unmutated, e.g. 'net.blantz.app.BuildInfoMetrics' (default: '*Application' and the generated 'net.blantz.metrics.*'). */
    abstract ListProperty<String> getMutationExcludes()
    /** Test classes (globs) PIT doesn't run (default: '*LiveTest'); slow timing tests go here. */
    abstract ListProperty<String> getMutationExcludedTests()
    /** PIT worker threads (default 4). */
    abstract Property<Integer> getMutationThreads()
    /** ArchUnit rules (field names of the generated ArchitectureRulesTest) this app doesn't check (default none). */
    abstract ListProperty<String> getArchRulesSkipped()
    /** JVM flags of the app's container image, e.g. '-Xmx256m' (default: '-XX:+ExitOnOutOfMemoryError' alone). */
    abstract ListProperty<String> getContainerJvmFlags()
    /** The image the app's image is built on, pinned by digest (default: the Java 27 runtime). */
    abstract Property<String> getContainerBaseImage()
    /** The image's CPU architectures (default: 'amd64' and 'arm64'); an app on a base image built for one names it. */
    abstract ListProperty<String> getContainerPlatforms()
}
