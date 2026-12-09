plugins {
    id("teleqc.android.library")
    id("teleqc.android.compose")
}

dependencies {
    // Components take the domain model (Tile, Rail, LoadState) directly.
    api(project(":core:model"))
    implementation(libs.coil.compose)
    testImplementation(project(":core:testing"))
}
