plugins {
    id("teleqc.android.library")
    id("teleqc.hilt")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    implementation(project(":core:model"))
    api(libs.okhttp)
    api(libs.retrofit)
    api(libs.kotlinx.serialization.json)
    implementation(libs.retrofit.kotlinx.serialization)
    testImplementation(project(":core:testing"))
    testImplementation(libs.okhttp.mockwebserver)
}
