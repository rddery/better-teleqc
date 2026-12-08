plugins {
    id("teleqc.android.library")
    id("teleqc.hilt")
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:network"))
    testImplementation(project(":core:testing"))
}
