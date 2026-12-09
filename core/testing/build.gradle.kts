plugins {
    id("teleqc.android.library")
    id("teleqc.android.compose")
}

// Shared test utilities: exposed as `api` so modules get them via testImplementation(project(":core:testing")).
dependencies {
    api(project(":core:model"))
    // Repository interfaces the fakes implement.
    api(project(":core:data"))
    // FixtureBackend serves captured feeds through the network layer's FeedFetcher.
    api(project(":core:network"))
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)
    api(libs.junit4)
    api(libs.truth)
    api(libs.turbine)
    api(libs.kotlinx.coroutines.test)
    api(platform(libs.compose.bom))
    api(libs.compose.ui.test.junit4)
    api(libs.coil.compose)
    api(libs.coil.test)
    // ApplicationProvider for rules that need a Context.
    api(libs.androidx.test.ext.junit)
}
