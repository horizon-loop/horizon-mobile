import java.util.Properties

// A plain Android app (no Kotlin Multiplatform): AGP's built-in Kotlin, the Compose compiler plugin, androidx.compose.
plugins {
    id("com.android.application") version "9.5.3"
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"
}

// The library version this sample builds: VERSION_NAME in android/gradle.properties (or -PhorizonVersion=x.y.z), so
// CI builds it against the artifacts it just published to Maven Local. An app writes the version literally:
//     implementation("com.horizonloop:horizon-compose:0.2.0")
val horizonVersion: String = providers.gradleProperty("horizonVersion").orNull
    ?: Properties().apply { rootDir.resolve("../../android/gradle.properties").reader().use(::load) }
        .getProperty("VERSION_NAME")

android {
    namespace = "com.horizonloop.sample.android"
    // horizon-compose's AAR asks for compileSdk 37.2 or newer (its androidx dependencies do).
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.horizonloop.sample.android"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }
}

dependencies {
    // The one line: Gradle module metadata picks the Android AAR (horizon-compose-android) for this app.
    implementation("com.horizonloop:horizon-compose:$horizonVersion")
    implementation("androidx.activity:activity-compose:1.13.0")
}
