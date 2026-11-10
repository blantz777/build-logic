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
}
