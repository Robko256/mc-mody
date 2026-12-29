#!/usr/bin/env bash
# Živé fotenie stavieb: klient beží a hneď vykonáva riadky, ktoré pribudnú do $SVET_DIR/cmd.txt (client/review/Live.java).
#   ziva.sh start            spustí klienta na pozadí (plochý svet), počká na „svet hotový“
#   ziva.sh do "<riadky>"    pridá príkazy (cmd, plan, clovek, bezludi, kam x y z cx cy cz, fov, shot meno, wait, reload, koniec) a počká, kým dobehnú
#   Textúry a modely sa dajú meniť za behu: skopírujú sa do build/resources/main a načítajú príkazom reload.
set -euo pipefail
cd "$(dirname "$0")/../.."
export SVET_DIR="${SVET_DIR:-/tmp/realms-ziva}" SVET_FLAT="${SVET_FLAT:-1}"
mkdir -p "$SVET_DIR"
case "${1:-}" in
  start) : > "$SVET_DIR/cmd.txt"; : > "$SVET_DIR/out.txt"
    REVIEW_TIMEOUT=20000 REVIEW_SIZE="${REVIEW_SIZE:-1920x1080}" REVIEW_SCREEN="${REVIEW_SIZE:-1920x1080}" REVIEW_SCENE=ziva setsid tools/review/capture.sh civilization sk_sk > "$SVET_DIR/log" 2>&1 &
    for _ in $(seq 110); do sleep 5; grep -q "svet hotový" "$SVET_DIR/out.txt" && { echo beží; exit 0; }; grep -q "Game crashed" "$SVET_DIR/log" && break; done; grep -m3 -E "Caused by|Exception" "$SVET_DIR/log" || true; tail -5 "$SVET_DIR/log"; exit 1 ;;
  do) n=$(wc -l < "$SVET_DIR/out.txt"); id=k$RANDOM; printf '%s\nshot %s\n' "$2" "$id" >> "$SVET_DIR/cmd.txt"
    for _ in $(seq "${3:-100}"); do sleep 1; grep -q "shot $id" "$SVET_DIR/out.txt" && break; done
    rm -f "$SVET_DIR/foto/$id.png"; tail -n +$((n + 1)) "$SVET_DIR/out.txt" | grep -v "$id" | cut -c1-300 || true ;;
  *) sed -n 2,6p "$0" ;;
esac
