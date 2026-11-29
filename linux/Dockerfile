# Linux runner for the Compose Desktop tests and screenshot shots (see linux/README.md, linux/run.sh).
# JDK 21 (Temurin) on Ubuntu 24.04 plus the shared libraries Skiko's Linux build loads (libGL, X11, fontconfig,
# FreeType). The tests render offscreen (Skia raster), so no display or Xvfb is needed. The repository is mounted at
# /repo; nothing from it is copied in. python3 + Pillow run tools/compare.py (`run.sh --compare`).
FROM eclipse-temurin:21-jdk-noble

RUN apt-get update \
    && apt-get install -y --no-install-recommends \
        fontconfig libfreetype6 \
        libgl1 libegl1 libx11-6 libxext6 libxrender1 libxi6 libxtst6 libxrandr2 libxcursor1 \
        python3 python3-pil \
    && rm -rf /var/lib/apt/lists/*

COPY linux-build.init.gradle.kts entrypoint.sh /opt/horizon/
RUN chmod +x /opt/horizon/entrypoint.sh

ENV GRADLE_USER_HOME=/gradle
WORKDIR /repo/android
ENTRYPOINT ["/opt/horizon/entrypoint.sh"]
