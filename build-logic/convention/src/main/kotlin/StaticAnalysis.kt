import org.gradle.api.Project

/**
 * ktlint + detekt on every module, and a per-module `ciCheck` task.
 * `./gradlew ciCheck` at the root runs the task in every module that has one.
 */
internal fun Project.configureStaticAnalysisAndCi(vararg checks: String) {
    pluginManager.apply(libs.pluginId("ktlint"))
    pluginManager.apply(libs.pluginId("detekt"))
    extensions.configure<org.jlleitschuh.gradle.ktlint.KtlintExtension>("ktlint") {
        android.set(true)
        ignoreFailures.set(false)
        filter { exclude { it.file.path.contains("/build/") } }
    }
    extensions.configure<dev.detekt.gradle.extensions.DetektExtension>("detekt") {
        buildUponDefaultConfig.set(true)
        config.setFrom(rootProject.file("config/detekt/detekt.yml"))
        parallel.set(true)
    }
    // Slack's Compose lint rules, only where Compose is used.
    pluginManager.withPlugin("org.jetbrains.kotlin.plugin.compose") {
        dependencies.add("lintChecks", libs.lib("slack-compose-lint-checks"))
    }
    tasks.register("ciCheck") {
        group = "verification"
        description = "Everything CI runs for this module."
        dependsOn("ktlintCheck", "detekt", *checks)
    }
}
