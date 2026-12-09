plugins {
    id("teleqc.android.library")
    id("teleqc.hilt")
    id("teleqc.coverage")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(project(":core:model"))
    api(libs.okhttp)
    api(libs.retrofit)
    api(libs.kotlinx.serialization.json)
    implementation(libs.retrofit.kotlinx.serialization)
    testImplementation(project(":core:testing"))
    testImplementation(libs.okhttp.mockwebserver)
}
