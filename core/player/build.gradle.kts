plugins {
    id("teleqc.android.library")
    id("teleqc.hilt")
}

dependencies {
    implementation(project(":core:model"))
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.dash)
    testImplementation(project(":core:testing"))
}
