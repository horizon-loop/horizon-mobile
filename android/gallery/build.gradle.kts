plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val shotsDir: String = rootProject.layout.buildDirectory.dir("hz-shots").get().asFile.path

android {
    namespace = "com.horizonloop.mobile.gallery"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.horizonloop.mobile.gallery"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.1.0"
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { test ->
                // Screenshot tests write `<screen>-<theme>.png` here for tools/compare.py.
                test.systemProperty("hz.shots", shotsDir)
                // Robolectric native graphics with hardware-accelerated pixel copy: shadows and blurs render.
                test.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                test.outputs.dir(shotsDir)
            }
        }
    }
}

dependencies {
    val bom = platform(libs.androidx.compose.bom)
    // The screens (shared with the iOS reference shots); they bring :horizon.
    implementation(project(":gallery-mobile"))
    implementation(bom)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(bom)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
