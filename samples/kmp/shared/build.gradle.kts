import java.util.Properties

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

// The library version this sample builds: VERSION_NAME in android/gradle.properties (or -PhorizonVersion=x.y.z), so
// CI builds it against the artifacts it just published to Maven Local. An app writes the version literally:
//     implementation("com.horizonloop:horizon-compose:0.2.2")
val horizonVersion: String = providers.gradleProperty("horizonVersion").orNull
    ?: Properties().apply { rootDir.resolve("../../android/gradle.properties").reader().use(::load) }
        .getProperty("VERSION_NAME")

kotlin {
    android {
        namespace = "com.horizonloop.sample.kmp.shared"
        // horizon-compose's AAR asks for compileSdk 37.2 or newer (its androidx dependencies do).
        compileSdk {
            version = release(37) { minorApiLevel = 2 }
        }
        minSdk = 26
    }

    // The iOS app links this framework (iosApp/project.yml runs embedAndSignAppleFrameworkForXcode).
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            // The one line: Gradle module metadata picks the Android AAR or the iOS klib (with Geist) per target.
            implementation("com.horizonloop:horizon-compose:$horizonVersion")
        }
    }
}
