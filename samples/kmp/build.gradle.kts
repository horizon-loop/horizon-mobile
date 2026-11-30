// A Kotlin Multiplatform app: one Compose UI in :shared (commonMain) on Horizon Mobile, shown by the Android app
// (:androidApp) and the iOS app (iosApp/, an Xcode project from XcodeGen hosting the shared view controller).
plugins {
    id("com.android.application") version "9.5.3" apply false
    id("com.android.kotlin.multiplatform.library") version "9.5.3" apply false
    id("org.jetbrains.kotlin.multiplatform") version "2.4.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    id("org.jetbrains.compose") version "1.13.0-rc01" apply false
}
