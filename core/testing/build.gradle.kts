plugins {
    id("teleqc.android.library")
    id("teleqc.android.compose")
}

// Shared test utilities: exposed as `api` so modules get them via testImplementation(project(":core:testing")).
dependencies {
    api(project(":core:model"))
    api(libs.junit4)
    api(libs.truth)
    api(libs.turbine)
    api(libs.kotlinx.coroutines.test)
    api(platform(libs.compose.bom))
    api(libs.compose.ui.test.junit4)
}
