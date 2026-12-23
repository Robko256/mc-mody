#!/usr/bin/env bash
# Snímky návrhov stavieb Civilization cez scénu „podniky“ v Economy (načíta ľubovoľné stavby zo stavebnice).
# CIV_SET=mc prepne na plány MineColonies (tools/art/civ/minecolonies.py).
# Použitie: tools/art/civ/capture.sh [stavba …]   Výstup: economy/build/review-captures/ (captures.json + PNG)
set -euo pipefail
cd "$(dirname "$0")/../../.."
export LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe JAVA_HOME=/opt/jdk-25 PATH=/opt/jdk-25/bin:$PATH
R=economy/run-review
mkdir -p $R && rm -rf $R/podniky && echo sk_sk > $R/review-lang.txt && echo podniky > $R/review-scene.txt
python3 tools/art/civ/main.py $R/podniky "$@"
(cd $R/podniky && ls -d */ | tr -d / > queue)
timeout 1500 xvfb-run -a -s "-screen 0 1280x720x24" ./gradlew :economy:runReviewCapture --no-parallel --max-workers=2 --console=plain
