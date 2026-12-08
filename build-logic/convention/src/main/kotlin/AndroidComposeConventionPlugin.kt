import com.android.build.api.dsl.CommonExtension
import io.github.takahirom.roborazzi.RoborazziExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

/** Compose + Compose for TV. Apply after teleqc.android.application / .library. */
class AndroidComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
        pluginManager.apply(libs.pluginId("roborazzi"))
        // Screenshot goldens live in <module>/src/test/screenshots and are committed.
        // Verified in CI; re-record after an intended UI change with ./gradlew recordRoborazziDebug.
        extensions.configure<RoborazziExtension> {
            outputDir.set(layout.projectDirectory.dir("src/test/screenshots"))
        }
        tasks.named("ciCheck") { dependsOn("verifyRoborazziDebug") }
        (extensions.getByName("android") as CommonExtension).buildFeatures.compose = true
        dependencies {
            val bom = platform(libs.lib("compose-bom"))
            add("implementation", bom)
            add("testImplementation", bom)
            add("androidTestImplementation", bom)
            add("implementation", libs.lib("compose-foundation"))
            add("implementation", libs.lib("compose-ui"))
            add("implementation", libs.lib("compose-ui-tooling-preview"))
            add("implementation", libs.lib("tv-material"))
            add("debugImplementation", libs.lib("compose-ui-tooling"))
            add("debugImplementation", libs.lib("compose-ui-test-manifest"))
            add("testImplementation", libs.lib("compose-ui-test-junit4"))
            add("testImplementation", libs.lib("roborazzi"))
            add("testImplementation", libs.lib("roborazzi-compose"))
            add("testImplementation", libs.lib("roborazzi-junit-rule"))
            add("androidTestImplementation", libs.lib("compose-ui-test-junit4"))
        }
    }
}
