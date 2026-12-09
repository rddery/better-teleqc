plugins {
    id("teleqc.android.library")
    id("teleqc.hilt")
    id("teleqc.coverage")
    alias(libs.plugins.room)
}

android {
    // Mapper tests read the real Applicaster captures that live with core:network's contract tests.
    sourceSets.named("test") { resources.srcDir("../network/src/test/resources") }
}

room {
    // Exported schemas are committed: they are the migration baseline for every released database version.
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    api(project(":core:model"))
    implementation(project(":core:network"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.datastore.preferences)
    implementation(libs.room.runtime)
    ksp(libs.room.compiler)
    testImplementation(project(":core:testing"))
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.room.testing)
}
