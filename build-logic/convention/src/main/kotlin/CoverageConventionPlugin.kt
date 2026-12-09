import kotlinx.kover.gradle.plugin.dsl.KoverProjectExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * Kover line coverage on the debug unit tests (JVM + Robolectric), with a floor that `ciCheck` enforces.
 * Generated code (Hilt, Dagger, Room, serializers) is excluded so the number measures code we wrote.
 * Apply after `teleqc.android.library`. Reports: `./gradlew :core:data:koverHtmlReportDebug`.
 */
class CoverageConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply(libs.pluginId("kover"))
        extensions.configure<KoverProjectExtension> {
            reports {
                filters {
                    excludes {
                        classes(
                            "*_Factory",
                            "*_Factory\$*",
                            "*_MembersInjector",
                            "*_Provide*Factory*",
                            "Hilt_*",
                            "*_HiltModules*",
                            "*Module_*",
                            "*_Impl",
                            "*_Impl\$*",
                            "*\$\$serializer",
                            "*.BuildConfig",
                            "dagger.hilt.internal.aggregatedroot.codegen.*",
                            "hilt_aggregated_deps.*",
                        )
                        annotatedBy("dagger.Module")
                    }
                }
                variant("debug") {
                    verify {
                        rule("Line coverage") { minBound(MIN_LINE_COVERAGE_PERCENT) }
                    }
                }
            }
        }
        tasks.named("ciCheck").configure { dependsOn("koverVerifyDebug") }
        Unit
    }

    private companion object {
        const val MIN_LINE_COVERAGE_PERCENT = 80
    }
}
