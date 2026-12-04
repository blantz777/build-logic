import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property

/** Per-app knobs for the lantz.app-conventions plugin. */
abstract class AppConventionsExtension {
    /** Whether `check` enforces the coverage gate (default true). */
    abstract Property<Boolean> getCoverageGate()
    /** Minimum LINE and BRANCH covered ratio (default 0.95). */
    abstract Property<BigDecimal> getCoverageMinimum()
    /** Class-file patterns left out of coverage, e.g. '**' + '/MyApplication.class'. */
    abstract ListProperty<String> getCoverageExcludes()
    /** Class names (globs) PIT leaves unmutated, e.g. 'com.lantz.app.BuildInfoMetrics' (default: '*Application' and the generated 'com.lantz.metrics.*'). */
    abstract ListProperty<String> getMutationExcludes()
    /** Test classes (globs) PIT doesn't run (default: '*LiveTest'); slow timing tests go here. */
    abstract ListProperty<String> getMutationExcludedTests()
    /** PIT worker threads (default 4). */
    abstract Property<Integer> getMutationThreads()
    /** ArchUnit rules (field names of the generated ArchitectureRulesTest) this app doesn't check (default none). */
    abstract ListProperty<String> getArchRulesSkipped()
}
