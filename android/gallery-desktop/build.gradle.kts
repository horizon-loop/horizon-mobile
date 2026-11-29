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
    // Screenshot tests write `<page>-<theme>.png` and `<story-id>-<theme>.png` (2x) here. Rendering is offscreen
    // (Skia raster), so no display is needed: headless AWT on macOS, plain or Xvfb on Linux.
    val manifest = rootProject.layout.projectDirectory.file("../docs/desktop/reference/manifest.json")
    systemProperty("hz.shots", shotsDir)
    systemProperty("hz.manifest", manifest.asFile.path)
    systemProperty("java.awt.headless", "true")
    // `-Phz.only=button,tree` shoots only stories and pages whose id starts with one of these.
    providers.gradleProperty("hz.only").orNull?.let { systemProperty("hz.only", it) }
    inputs.file(manifest)
    outputs.dir(shotsDir)
}
