plugins {
    id("teleqc.jvm.library")
}

dependencies {
    // JsonElement only (no codegen): ImageProxy rewrites the imageproxy `operations` JSON parameter.
    implementation(libs.kotlinx.serialization.json)
}
