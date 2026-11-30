plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

/**
 * The phone gallery's screens (commonMain, package `com.horizonloop.mobile.gallery`), built only from Horizon Mobile:
 * the Android app `:gallery` shows them, and the iOS tests render them on the simulator as the reference shots for
 * `tools/compare.py` (`./gradlew :gallery-mobile:iosSimulatorArm64Test`, shots in `android/build/hz-shots-ios`).
 */
kotlin {
    android {
        namespace = "com.horizonloop.mobile.gallery.screens"
        compileSdk {
            version = release(37) { minorApiLevel = 2 }
        }
        minSdk = 26
    }

    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            api(project(":horizon"))
            implementation(libs.compose.mp.navigationevent.compose)
        }
        androidMain.dependencies {
            // The app's androidx versions (BOM, navigationevent), as before the screens moved here.
            implementation(project.dependencies.platform(libs.androidx.compose.bom))
            implementation(libs.androidx.navigationevent.compose)
        }
        iosTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.compose.mp.ui.test)
        }
    }
}

val shotsDir: String = rootProject.layout.buildDirectory.dir("hz-shots-ios").get().asFile.path

tasks.withType<org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest>().configureEach {
    // simctl hands SIMCTL_CHILD_* variables to the test process without the prefix.
    environment("SIMCTL_CHILD_HZ_SHOTS", shotsDir)
    outputs.dir(shotsDir)
    // Simulator names repeat across runtimes: `-Phz.iosSimulator=<udid>` picks one.
    providers.gradleProperty("hz.iosSimulator").orNull?.let { device.set(it) }
}
