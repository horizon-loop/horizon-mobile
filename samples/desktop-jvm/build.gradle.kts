import java.util.Properties

// A Compose Desktop app (Kotlin/JVM, not multiplatform) on macOS, Windows or Linux.
plugins {
    kotlin("jvm") version "2.4.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"
    id("org.jetbrains.compose") version "1.13.0-rc01"
}

// The library version this sample builds: VERSION_NAME in android/gradle.properties (or -PhorizonVersion=x.y.z), so
// CI builds it against the artifacts it just published to Maven Local. An app writes the version literally:
//     implementation("com.horizonloop:horizon-compose:0.2.2")
val horizonVersion: String = providers.gradleProperty("horizonVersion").orNull
    ?: Properties().apply { rootDir.resolve("../../android/gradle.properties").reader().use(::load) }
        .getProperty("VERSION_NAME")

// JDK 17, the oldest the library supports (its desktop classes are Java 17 bytecode).
kotlin {
    jvmToolchain(17)
}

dependencies {
    // The one line: Gradle module metadata picks the desktop JVM jar (horizon-compose-desktop) for this app.
    implementation("com.horizonloop:horizon-compose:$horizonVersion")
    // Skiko for the OS that runs the build (use compose.desktop.macos_arm64 etc. to package for others).
    implementation(compose.desktop.currentOs)
}

compose.desktop {
    application {
        mainClass = "com.horizonloop.sample.desktop.MainKt"
        jvmArgs += "-Dapple.awt.application.name=Horizon Sample"
        nativeDistributions {
            packageName = "HorizonSample"
            packageVersion = "1.0.0"
        }
    }
}
