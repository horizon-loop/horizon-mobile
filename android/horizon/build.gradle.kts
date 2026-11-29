plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.horizonloop.mobile"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        minSdk = 26
    }

    testOptions {
        targetSdk = 36
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

/**
 * Geist lives once, in `fonts/geist` at the repository root. Android font resources need lowercase snake-case
 * names, so this task copies the TTFs into a generated res directory that AGP adds to every variant.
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

dependencies {
    val bom = platform(libs.androidx.compose.bom)
    implementation(bom)
    api(libs.androidx.compose.foundation)
    api(libs.androidx.compose.ui)
    api(libs.androidx.compose.ui.graphics)
    api(libs.androidx.compose.ui.text)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.navigationevent.compose)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(bom)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.activity.compose)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
