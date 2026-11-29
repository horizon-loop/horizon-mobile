plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

/**
 * One Compose Multiplatform library, three source sets:
 * - commonMain (`com.horizonloop.core`): scale-agnostic engine shared by both targets.
 * - androidMain (`com.horizonloop.mobile`): the phone library on androidx.compose (BOM-pinned), Geist as resources.
 * - desktopMain (`com.horizonloop.desktop`): the desktop (web density) library, Inter and JetBrains Mono on the
 *   classpath.
 */
kotlin {
    android {
        namespace = "com.horizonloop.mobile"
        compileSdk {
            version = release(37) { minorApiLevel = 2 }
        }
        minSdk = 26
        androidResources { enable = true }
        withHostTest {
            isIncludeAndroidResources = true
            targetSdk { version = release(36) }
        }
    }

    jvm("desktop")

    sourceSets {
        commonMain.dependencies {
            api(libs.compose.mp.foundation)
            api(libs.compose.mp.ui)
        }
        androidMain.dependencies {
            val bom = project.dependencies.platform(libs.androidx.compose.bom)
            implementation(bom)
            api(libs.androidx.compose.foundation)
            api(libs.androidx.compose.ui)
            api(libs.androidx.compose.ui.graphics)
            api(libs.androidx.compose.ui.text)
            implementation(libs.androidx.core.ktx)
            implementation(libs.androidx.navigationevent.compose)
        }
        getByName("androidHostTest").dependencies {
            implementation(project.dependencies.platform(libs.androidx.compose.bom))
            implementation(libs.junit)
            implementation(libs.robolectric)
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.test.ext.junit)
            implementation(libs.androidx.compose.ui.test.junit4)
            implementation(libs.androidx.compose.ui.test.manifest)
        }
        getByName("desktopMain").dependencies {
            // JetBrains Runtime's public API: the macOS custom title bar when the app runs on JBR (HzWindow).
            implementation(libs.jbr.api)
        }
        getByName("desktopTest").dependencies {
            implementation(libs.compose.mp.ui.test)
            implementation(libs.junit)
        }
    }
}

/**
 * Geist lives once, in `fonts/geist` at the repository root. Android font resources need lowercase snake-case
 * names, so this task copies the TTFs into a generated res directory that AGP adds to the Android variant.
 */
abstract class GeistFontsTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val fontDir: DirectoryProperty

    @get:OutputDirectory
    abstract val resDir: DirectoryProperty

    @TaskAction
    fun copy() {
        val out = resDir.get().asFile.resolve("font").apply { deleteRecursively(); mkdirs() }
        fontDir.get().asFile.listFiles { f -> f.extension == "ttf" }!!.forEach { ttf ->
            // Geist-SemiBold.ttf -> geist_semibold.ttf, GeistMono-Regular.ttf -> geist_mono_regular.ttf
            val name = ttf.nameWithoutExtension.replace("GeistMono", "Geist_Mono").replace('-', '_').lowercase()
            ttf.copyTo(out.resolve("$name.ttf"), overwrite = true)
        }
    }
}

val geistFonts = tasks.register<GeistFontsTask>("geistFonts") {
    fontDir.set(rootProject.layout.projectDirectory.dir("../fonts/geist"))
    resDir.set(layout.buildDirectory.dir("generated/geist/res"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.res?.addGeneratedSourceDirectory(geistFonts, GeistFontsTask::resDir)
    }
}

/**
 * Inter and JetBrains Mono live once, in `fonts/desktop` at the repository root (shared with the Swift package).
 * The desktop jar carries them, with their OFL texts, under `com/horizonloop/desktop/fonts` (see HzDesktopFonts).
 */
val desktopFonts = tasks.register<Sync>("desktopFonts") {
    from(rootProject.layout.projectDirectory.dir("../fonts/desktop")) {
        include("*.ttf", "*.txt")
    }
    into(layout.buildDirectory.dir("generated/desktopFonts/com/horizonloop/desktop/fonts"))
}

kotlin.sourceSets.named("desktopMain") {
    resources.srcDir(desktopFonts.map { layout.buildDirectory.dir("generated/desktopFonts").get() })
}
