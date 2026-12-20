#!/usr/bin/env bash
# Skutočné snímky z Minecraft klienta pre REALMS Review Studio (bez displeja: Xvfb + Mesa llvmpipe).
# Použitie: tools/review/capture.sh [modul]   (predvolene economy) → <modul>/build/review-captures/
set -euo pipefail
cd "$(dirname "$0")/../.."
MOD="${1:-economy}"
export LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe
if [ -d /opt/jdk-25 ]; then export JAVA_HOME=/opt/jdk-25 PATH=/opt/jdk-25/bin:$PATH; fi
timeout 1200 xvfb-run -a -s "-screen 0 1280x720x24" \
  ./gradlew ":$MOD:runReviewCapture" --no-parallel --max-workers=2 --console=plain
test -s "$MOD/build/review-captures/captures.json"
python3 -I -c "import json,sys;d=json.load(open(sys.argv[1]));print(len(d['shots']),'snímok, chyby:',d['errors']);sys.exit(1 if d['errors'] else 0)" "$MOD/build/review-captures/captures.json"
