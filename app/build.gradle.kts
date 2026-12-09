plugins {
    id("teleqc.android.application")
    id("teleqc.android.compose")
    id("teleqc.hilt")
    alias(libs.plugins.kotlin.serialization)
}

// Release version comes from the git tag in CI: ./gradlew assembleRelease -PversionName=1.2.3
val appVersionName = (findProperty("versionName") as String?) ?: "0.1.0-dev"
val appVersionCode =
    appVersionName
        .substringBefore('-')
        .split('.')
        .map { it.toInt() }
        .let { (major, minor, patch) -> major * 10_000 + minor * 100 + patch }
        .coerceAtLeast(1)

android {
    namespace = "ca.betterteleqc.tv"
    defaultConfig {
        applicationId = "ca.betterteleqc.tv"
        versionName = appVersionName
        versionCode = appVersionCode
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // BuildConfig.DEBUG gates the playback lab.
    buildFeatures { buildConfig = true }
    // Captured Applicaster feeds, served by FixtureBackend in the end-to-end tests.
    sourceSets.named("test") { resources.srcDir("../core/network/src/test/resources") }

    signingConfigs {
        create("release") {
            // Never in the repo: CI decodes the keystore and exports these.
            System.getenv("TQ_KEYSTORE")?.let { storeFile = file(it) }
            storePassword = System.getenv("TQ_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("TQ_KEY_ALIAS")
            keyPassword = System.getenv("TQ_KEY_PASSWORD")
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release").takeIf { System.getenv("TQ_KEYSTORE") != null }
        }
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:data"))
    implementation(project(":core:network"))
    implementation(project(":feature:home"))
    implementation(project(":feature:browse"))
    implementation(project(":feature:details"))
    implementation(project(":feature:live"))
    implementation(project(":feature:search"))
    implementation(project(":feature:settings"))
    implementation(project(":feature:player"))
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.profileinstaller)
    testImplementation(project(":core:testing"))
    // End-to-end screen tests: the real repositories and Room, with captured feeds instead of the network.
    testImplementation(libs.hilt.android.testing)
    kspTest(libs.hilt.compiler)
    kspTest(libs.kotlin.metadata.jvm)
    androidTestImplementation(project(":core:testing"))
}

ksp {
    // Check every Hilt module's bindings at compile time, not only those reached from today's screens: the data
    // layer is wired before the screens that use it.
    arg("dagger.fullBindingGraphValidation", "ERROR")
}
