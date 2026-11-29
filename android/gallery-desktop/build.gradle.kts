plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

val shotsDir: String = layout.buildDirectory.dir("hz-shots").get().asFile.path

dependencies {
    // :horizon's desktop target brings Compose UI + foundation; ui-desktop carries Skiko for every desktop OS.
    implementation(project(":horizon"))
    testImplementation(libs.junit)
}

compose.desktop {
    application {
        mainClass = "com.horizonloop.desktop.gallery.MainKt"
        // macOS menu-bar name (otherwise "MainKt"); a plain system property, ignored elsewhere.
        jvmArgs += "-Dapple.awt.application.name=Horizon Desktop Gallery"
    }
}

tasks.test {
    // Screenshot tests write `<page>-<theme>.png` (2x) here. Rendering is offscreen (Skia raster), so no display is
    // needed: headless AWT on macOS, plain or Xvfb on Linux.
    systemProperty("hz.shots", shotsDir)
    systemProperty("java.awt.headless", "true")
    outputs.dir(shotsDir)
}
