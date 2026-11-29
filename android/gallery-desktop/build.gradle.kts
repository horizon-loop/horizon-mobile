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

/**
 * JetBrains Runtime 21 (provisioned by the foojay resolver): the gallery runs and ships on it, so macOS gets the 44pt
 * custom title bar with centred traffic lights (`HzWindow`). Resolved only for the tasks that launch or package the
 * app, so tests and library builds never download it; the library itself falls back on stock JDKs.
 */
val jbr = javaToolchains.launcherFor {
    languageVersion = JavaLanguageVersion.of(21)
    vendor = JvmVendorSpec.JETBRAINS
}
val launchesApp = gradle.startParameter.taskNames.any { name ->
    listOf("run", "package", "Distributable", "Distribution", "Uber").any { name.substringAfterLast(':').contains(it, ignoreCase = true) }
}

compose.desktop {
    application {
        mainClass = "com.horizonloop.desktop.gallery.MainKt"
        if (launchesApp) javaHome = jbr.get().metadata.installationPath.asFile.absolutePath
        // macOS menu-bar name (otherwise "MainKt"); a plain system property, ignored elsewhere.
        jvmArgs += "-Dapple.awt.application.name=Horizon Desktop Gallery"
        // `-Phz.chrome=drawn` runs the drawn (Windows/Linux) title bar on any OS; `mac` forces the native one.
        providers.gradleProperty("hz.chrome").orNull?.let { jvmArgs += "-Dhz.chrome=$it" }
        nativeDistributions {
            packageName = "HorizonDesktopGallery"
            packageVersion = "1.0.0"
        }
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
    filter { excludeTestsMatching("*JbrTitleBarTest") }
}

/**
 * The JetBrains Runtime title bar in a real window (`JbrTitleBarTest`): needs macOS with a display, runs on JBR 21.
 * `./gradlew :gallery-desktop:jbrTest`.
 */
val jbrTest by tasks.registering(Test::class) {
    description = "Runs the macOS custom title bar test in a real window on JetBrains Runtime."
    group = "verification"
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    javaLauncher = jbr
    filter { includeTestsMatching("*JbrTitleBarTest") }
    systemProperty("hz.jbrTest", "true")
    systemProperty("java.awt.headless", "false")
    outputs.upToDateWhen { false }
}
