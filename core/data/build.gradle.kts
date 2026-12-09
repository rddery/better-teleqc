plugins {
    id("teleqc.android.library")
    id("teleqc.hilt")
    id("teleqc.coverage")
    alias(libs.plugins.room)
}

room {
    // Exported schemas are committed: they are the migration baseline for every released database version.
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    api(project(":core:model"))
    implementation(project(":core:network"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.room.runtime)
    ksp(libs.room.compiler)
    testImplementation(project(":core:testing"))
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.room.testing)
}
