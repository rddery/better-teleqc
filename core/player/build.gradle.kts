plugins {
    id("teleqc.android.library")
    id("teleqc.hilt")
}

dependencies {
    implementation(project(":core:model"))
    testImplementation(project(":core:testing"))
}
