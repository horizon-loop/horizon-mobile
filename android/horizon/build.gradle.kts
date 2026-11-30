plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.maven.publish)
    alias(libs.plugins.dokka)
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

    // Published bytecode for Java 17 (class version 61) and only JDK 17 APIs (`-Xjdk-release`), so desktop apps on
    // JDK 17+ can use it; the build itself and the gallery run on JDK / JBR 21.
    jvm("desktop") {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
            freeCompilerArgs.add("-Xjdk-release=17")
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(libs.compose.mp.foundation)
            api(libs.compose.mp.ui)
        }
        androidMain.dependencies {
            // api, so the published API variant (the consumer's compile classpath) carries the BOM's versions for
            // the versionless androidx.compose dependencies below, not only the runtime variant.
            api(project.dependencies.platform(libs.androidx.compose.bom))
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
 * Geist lives once, in the Swift package's `ios/Sources/HorizonMobile/Fonts` (SwiftPM needs real files inside the
 * target). Android font resources need lowercase snake-case names, so this task copies the TTFs into a generated res
 * directory that AGP adds to the Android variant.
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
    fontDir.set(rootProject.layout.projectDirectory.dir("../ios/Sources/HorizonMobile/Fonts"))
    resDir.set(layout.buildDirectory.dir("generated/geist/res"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.res?.addGeneratedSourceDirectory(geistFonts, GeistFontsTask::resDir)
    }
}

/**
 * Inter and JetBrains Mono live once, in the Swift package's `ios/Sources/HorizonDesktop/Fonts`. The desktop jar
 * carries them, with their OFL texts, under `com/horizonloop/desktop/fonts` (see HzDesktopFonts).
 */
val desktopFonts = tasks.register<Sync>("desktopFonts") {
    from(rootProject.layout.projectDirectory.dir("../ios/Sources/HorizonDesktop/Fonts")) {
        include("*.ttf", "*.txt")
    }
    into(layout.buildDirectory.dir("generated/desktopFonts/com/horizonloop/desktop/fonts"))
}

kotlin.sourceSets.named("desktopMain") {
    resources.srcDir(desktopFonts.map { layout.buildDirectory.dir("generated/desktopFonts").get() })
}

/**
 * LICENSE, NOTICE and the Geist OFL text ride in every published jar under `META-INF/horizon-compose/` (a path of
 * its own, so apps that merge several libraries' `META-INF` files see no clash): the Apache-2.0 NOTICE asks
 * redistributions to carry it, and the OFL asks each copy of the fonts to carry its licence. commonMain resources
 * reach the AAR's classes.jar and the desktop jar; the sources, javadoc and root metadata jars add them below. (Inter
 * and JetBrains Mono already carry their OFL texts next to the fonts in the desktop jar.) `withType` names the
 * org.gradle.jvm.tasks.Jar type explicitly: the Kotlin DSL's bare `Jar` matches none of KMP's or the plugin's tasks.
 */
val legalFiles = tasks.register<Sync>("legalFiles") {
    val repo = rootProject.layout.projectDirectory.dir("..")
    from(repo.file("LICENSE"), repo.file("NOTICE"))
    from(repo.file("ios/Sources/HorizonMobile/Fonts/OFL.txt")) { rename { "Geist-OFL-1.1.txt" } }
    into(layout.buildDirectory.dir("generated/legal/META-INF/horizon-compose"))
}

kotlin.sourceSets.named("commonMain") {
    resources.srcDir(legalFiles.map { layout.buildDirectory.dir("generated/legal").get() })
}

tasks.withType<org.gradle.jvm.tasks.Jar>()
    .matching { t -> listOf("sourcesJar", "javadoc", "allMetadataJar").any { t.name.contains(it, ignoreCase = true) } }
    .configureEach {
        from(legalFiles) { into("META-INF/horizon-compose") }
        duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    }

dokka {
    moduleName.set("horizon-compose")
}

/**
 * Published as `com.horizonloop:horizon-compose` (docs/RELEASING.md): the root module's Gradle metadata points
 * Android consumers at `horizon-compose-android` (AAR) and JVM consumers at `horizon-compose-desktop` (jar), so an
 * app adds the one root coordinate. GROUP and VERSION_NAME come from `android/gradle.properties`. Sources jars come
 * from KMP, the javadoc jar from Dokka (HTML). The Central Portal upload needs `mavenCentralUsername` and
 * `mavenCentralPassword` (a portal user token); `publishAndReleaseToMavenCentral` uploads and releases (the release
 * workflow), `publishToMavenCentral` only uploads for review in the portal. Signing uses the in-memory key from
 * `signingInMemoryKey` (+ `signingInMemoryKeyPassword`), which the release workflow passes; without one (local
 * `publishToMavenLocal`, CI) the artifacts are left unsigned, and the portal rejects an unsigned upload.
 */
mavenPublishing {
    publishToMavenCentral()
    if (providers.gradleProperty("signingInMemoryKey").isPresent) signAllPublications()
    // groupId and version: the plugin reads GROUP and VERSION_NAME itself.
    coordinates(artifactId = "horizon-compose")
    pom {
        name.set("Horizon Compose")
        description.set(
            "HorizonUI for Jetpack Compose (Horizon Mobile, Android) and Compose Desktop (macOS, Windows, Linux).",
        )
        inceptionYear.set("2026")
        url.set("https://github.com/horizon-loop/horizon-native")
        licenses {
            license {
                name.set("Apache-2.0")
                url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                distribution.set("repo")
            }
            license {
                name.set("OFL-1.1")
                url.set("https://openfontlicense.org/open-font-license-official-text/")
                distribution.set("repo")
                comments.set("The bundled Geist, Inter and JetBrains Mono fonts.")
            }
        }
        developers {
            developer {
                id.set("horizonloop")
                name.set("HorizonLoop SRL")
                url.set("https://horizonloop.com")
            }
        }
        scm {
            url.set("https://github.com/horizon-loop/horizon-native")
            connection.set("scm:git:https://github.com/horizon-loop/horizon-native.git")
            developerConnection.set("scm:git:ssh://git@github.com/horizon-loop/horizon-native.git")
        }
    }
}
