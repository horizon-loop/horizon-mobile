// Applied by linux/entrypoint.sh: Linux builds of the mounted repository write to `<project>/build/linux` (shots in
// android/gallery-desktop/build/linux/hz-shots), so they never clobber the host's macOS outputs in `build/`.
gradle.beforeProject {
    layout.buildDirectory.set(layout.projectDirectory.dir("build/linux"))
}
