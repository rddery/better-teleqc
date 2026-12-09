plugins {
    id("teleqc.android.library")
    id("teleqc.hilt")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:network"))
    api(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.dash)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.datasource.okhttp)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.androidx.core.ktx)
    testImplementation(project(":core:testing"))
    testImplementation(libs.okhttp.mockwebserver)
    androidTestImplementation(libs.truth)
    // TestStream: the bundled local DASH stream and the interceptor that serves it.
    androidTestImplementation(project(":core:testing"))
}
