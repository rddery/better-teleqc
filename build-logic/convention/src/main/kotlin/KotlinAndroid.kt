import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

/** Shared Android + Kotlin settings for application and library modules. */
internal fun Project.configureKotlinAndroid(android: CommonExtension) {
    android.apply {
        compileSdk {
            version = release(libs.int("compileSdk")) { minorApiLevel = libs.int("compileSdkMinor") }
        }
        defaultConfig.minSdk = libs.int("minSdk")
        compileOptions.sourceCompatibility = JavaVersion.VERSION_17
        compileOptions.targetCompatibility = JavaVersion.VERSION_17
        testOptions.unitTests.isIncludeAndroidResources = true
        testOptions.unitTests.isReturnDefaultValues = true
        lint.apply {
            abortOnError = true
            // ciCheck runs lintDebug; assembleRelease must not pay for a second full lint pass.
            checkReleaseBuilds = false
            checkDependencies = false
            warningsAsErrors = false
            lintConfig = rootProject.file("config/lint/lint.xml")
        }
    }
    // AGP 9 ships built-in Kotlin support: no org.jetbrains.kotlin.android plugin.
    extensions.configure<KotlinAndroidProjectExtension> { configureKotlinCompiler() }
}

internal fun Project.configureKotlinJvm() {
    extensions.configure<org.gradle.api.plugins.JavaPluginExtension> {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    extensions.configure<KotlinJvmProjectExtension> { configureKotlinCompiler() }
}

private fun org.jetbrains.kotlin.gradle.dsl.KotlinProjectExtension.configureKotlinCompiler() {
    val opts = when (this) {
        is KotlinAndroidProjectExtension -> compilerOptions
        is KotlinJvmProjectExtension -> compilerOptions
        else -> return
    }
    opts.jvmTarget.set(JvmTarget.JVM_17)
    opts.allWarningsAsErrors.set(true)
    opts.freeCompilerArgs.addAll("-Xjdk-release=17")
}
