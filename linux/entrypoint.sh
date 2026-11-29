#!/bin/sh
# Runs inside the image: Gradle in /repo/android with the Gradle home, the project cache and Kotlin's per-project
# dir on the /gradle volume (outside the mounted repository), and build outputs in build/linux (init script).
set -eu
if [ "${1:-}" = "--compare" ]; then
    shift
    exec python3 /repo/tools/compare.py --desktop "$@"
fi
exec ./gradlew \
    --init-script /opt/horizon/linux-build.init.gradle.kts \
    --project-cache-dir /gradle/project-cache \
    -Pkotlin.project.persistent.dir=/gradle/kotlin-project \
    "$@"
