#!/usr/bin/env bash
# Builds the Linux image and runs the Compose Desktop tests in it against this checkout (see linux/README.md).
#
#   linux/run.sh                                  :horizon:desktopTest and :gallery-desktop:test (shots + checks)
#   linux/run.sh :gallery-desktop:test -Phz.only=button --rerun   any Gradle arguments instead
#   linux/run.sh --compare                        score the Linux shots against docs/desktop/reference
#
# Shots: android/gallery-desktop/build/linux/hz-shots; sheets: android/gallery-desktop/build/linux/compare. The Gradle
# home and caches live in the Docker volume `horizon-native-gradle`, so reruns skip the downloads
# (`docker volume rm horizon-native-gradle` resets them).
set -euo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
repo="$(dirname "$here")"
image="${HZ_LINUX_IMAGE:-horizon-native-linux}"
volume="${HZ_LINUX_GRADLE_VOLUME:-horizon-native-gradle}"

docker build --quiet --tag "$image" "$here" >/dev/null

if [ "${1:-}" = "--compare" ]; then
    shift
    shots=/repo/android/gallery-desktop/build/linux
    set -- --compare "$shots/hz-shots" --out "$shots/compare" "$@"
elif [ "$#" -eq 0 ]; then
    set -- :horizon:desktopTest :gallery-desktop:test
fi

tty=
[ -t 1 ] && tty=--tty
exec docker run --rm --init $tty \
    --volume "$repo:/repo" \
    --volume "$volume:/gradle" \
    "$image" "$@"
