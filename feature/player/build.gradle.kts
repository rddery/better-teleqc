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
    testImplementation(libs.media3.test.utils)
    testImplementation(libs.media3.test.utils.robolectric)
    // PlayerEndToEndTest: fakes and the bundled local DASH stream (TestStream).
    androidTestImplementation(project(":core:testing"))
    androidTestImplementation(libs.truth)
}
