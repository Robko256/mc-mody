#!/usr/bin/env bash
# Video zo snímok po tikoch (metóda film v scenári snímok): <priečinok snímok>/video/<meno>/*.png -> <meno>.mp4, 20 snímok za sekundu.
# Použitie: tools/review/video.sh civilization/build/review-captures/sk_sk
set -euo pipefail
for D in "$1"/video/*/; do
  N="$(basename "$D")"
  ffmpeg -v error -y -framerate 20 -i "$D%04d.png" -c:v libx264 -preset slow -crf 22 -pix_fmt yuv420p -movflags +faststart "$1/video/$N.mp4"
  ls -l "$1/video/$N.mp4"
done
