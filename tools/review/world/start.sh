#!/usr/bin/env bash
# Živé fotenie modu World: spustí klienta so svetom a čaká na príkazy (tools/review/world/c.sh). SVET_FLAT=1 = plochý svet.
cd "$(dirname "$0")/../../.."
export SVET_DIR="${SVET_DIR:-/tmp/w}" LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe REVIEW_SIZE="${REVIEW_SIZE:-1920x1080}"
[ -d /opt/jdk-25 ] && export JAVA_HOME=/opt/jdk-25
mkdir -p "$SVET_DIR"; : > "$SVET_DIR/cmd.txt"; : > "$SVET_DIR/out.txt"
timeout "${REVIEW_TIMEOUT:-14000}" xvfb-run -a -s "-screen 0 1920x1080x24" ./gradlew :world:runReviewCapture --no-parallel --console=plain > "$SVET_DIR/log" 2>&1
