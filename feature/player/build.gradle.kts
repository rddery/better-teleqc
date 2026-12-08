plugins {
    id("teleqc.android.feature")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    implementation(project(":core:player"))
    implementation(libs.media3.ui)
    implementation(libs.media3.session)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(project(":core:network"))
}
