import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.withType

/** JVM unit + Robolectric + instrumented test dependencies shared by every Android module. */
internal fun Project.configureTesting() {
    dependencies {
        add("testImplementation", libs.lib("junit4"))
        add("testImplementation", libs.lib("truth"))
        add("testImplementation", libs.lib("turbine"))
        add("testImplementation", libs.lib("kotlinx-coroutines-test"))
        add("testImplementation", libs.lib("robolectric"))
        add("testImplementation", libs.lib("androidx-test-ext-junit"))
        add("androidTestImplementation", libs.lib("androidx-test-ext-junit"))
        add("androidTestImplementation", libs.lib("androidx-test-espresso-core"))
    }
    tasks.withType<Test>().configureEach {
        // Robolectric fetches android-all jars from Maven Central at runtime; Central
        // rate-limits the cloud proxy, so use Google's mirror of Central instead.
        systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2/")
        maxHeapSize = "2g"
        // Modules with only a screenshots dir (or no tests yet) must not fail the build.
        failOnNoDiscoveredTests.set(false)
        testLogging { events("failed"); showStandardStreams = false }
    }
}
