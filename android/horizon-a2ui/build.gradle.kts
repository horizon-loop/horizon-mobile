plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.maven.publish)
    alias(libs.plugins.dokka)
}

/**
 * HorizonUI for the A2UI Jetpack Compose renderer (`androidx.a2ui.compose`): the HorizonUI catalog and the A2UI Basic
 * Catalog drawn with Horizon Mobile. Android only: the renderer ships Android AARs only (no desktop JVM or iOS
 * variants), so Horizon Desktop has no A2UI renderer on Compose yet.
 */
android {
    namespace = "com.horizonloop.a2ui"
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
            all { test ->
                // The fixtures live once, next to the Swift tests; the screenshots land in android/build/a2ui-shots.
                val shots = rootProject.layout.buildDirectory.dir("a2ui-shots").get().asFile
                test.systemProperty("hz.a2ui.fixtures",
                    rootProject.layout.projectDirectory.dir("../ios/Tests/HorizonA2UITests/Fixtures").asFile.path)
                test.systemProperty("hz.a2ui.shots", shots.path)
                test.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                test.inputs.dir(rootProject.layout.projectDirectory.dir("../ios/Tests/HorizonA2UITests/Fixtures"))
                test.outputs.dir(shots)
            }
        }
    }
}

/**
 * The HorizonUI catalog (`catalog.json`, synced from the web library) and the icon table (`icons.json`) live once, in
 * the Swift package's `ios/Sources/HorizonA2UI/Resources`; the jar carries them under `com/horizonloop/a2ui/`, with
 * LICENSE and NOTICE under `META-INF/horizon-compose-a2ui/`.
 */
abstract class A2uiResources : DefaultTask() {
    @get:InputFiles abstract val json: ConfigurableFileCollection
    @get:InputFiles abstract val legal: ConfigurableFileCollection
    @get:OutputDirectory abstract val outputDir: DirectoryProperty

    @TaskAction
    fun copy() {
        val root = outputDir.get().asFile.apply { deleteRecursively() }
        val data = root.resolve("com/horizonloop/a2ui").apply { mkdirs() }
        json.forEach { it.copyTo(data.resolve(it.name), overwrite = true) }
        val meta = root.resolve("META-INF/horizon-compose-a2ui").apply { mkdirs() }
        legal.forEach { it.copyTo(meta.resolve(it.name), overwrite = true) }
    }
}

val a2uiResources = tasks.register<A2uiResources>("a2uiResources") {
    val repo = rootProject.layout.projectDirectory.dir("..")
    json.from(repo.file("ios/Sources/HorizonA2UI/Resources/catalog.json"),
        repo.file("ios/Sources/HorizonA2UI/Resources/icons.json"))
    legal.from(repo.file("LICENSE"), repo.file("NOTICE"))
    outputDir.set(layout.buildDirectory.dir("generated/a2uiResources"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.resources?.addGeneratedSourceDirectory(a2uiResources, A2uiResources::outputDir)
    }
}

dependencies {
    val bom = platform(libs.androidx.compose.bom)
    api(project(":horizon"))
    api(libs.androidx.a2ui.compose.ui)
    implementation(libs.androidx.a2ui.engine)
    implementation(libs.androidx.activity.compose)
    api(bom)

    testImplementation(bom)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.compose.ui.test.manifest)
}

dokka {
    moduleName.set("horizon-compose-a2ui")
}

/**
 * Published as `com.horizonloop:horizon-compose-a2ui` next to `com.horizonloop:horizon-compose` (docs/RELEASING.md),
 * with the same setup: GROUP and VERSION_NAME from `android/gradle.properties`, the release AAR with sources and a
 * Dokka javadoc jar, the Central Portal upload with `mavenCentralUsername` / `mavenCentralPassword`, and signing
 * with the in-memory key from `signingInMemoryKey` (+ `signingInMemoryKeyPassword`) when the release workflow passes
 * one (local `publishToMavenLocal` and CI leave the artifacts unsigned).
 */
mavenPublishing {
    publishToMavenCentral()
    if (providers.gradleProperty("signingInMemoryKey").isPresent) signAllPublications()
    coordinates(artifactId = "horizon-compose-a2ui")
    pom {
        name.set("Horizon Compose A2UI")
        description.set(
            "HorizonUI as an A2UI catalog for the Jetpack Compose A2UI renderer (androidx.a2ui), drawn with " +
                "Horizon Mobile.",
        )
        inceptionYear.set("2026")
        url.set("https://github.com/horizon-loop/horizon-native")
        licenses {
            license {
                name.set("Apache-2.0")
                url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                distribution.set("repo")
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
