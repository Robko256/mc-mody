#!/usr/bin/env bash
# Hranie skutočného klienta rukou: klávesy, myš, snímky a video na vlastnom virtuálnom displeji (Xvfb + xdotool).
# Pravidlá hrania a hodnotenia: .claude/skills/realms-playtesting/SKILL.md
#   play.sh start [modul]        spustí klienta (economy, civilization, governance, elite; religion = všetkých päť naraz); vráti sa, keď beží okno
#                                v menu tlačidlo „Create Test World“ (536 408) založí rýchly plochý svet
#   play.sh key <kláves…>        stlačí a pustí (e, Escape, b, r, F3, space…)
#   play.sh hold <s> <kláves…>   podrží naraz: hold 2 w, hold 1.5 w space, hold 1 Control_L w
#   play.sh look <dx> <dy>       otočí pohľad o body myši (v hre); kladné = doprava, dole
#   play.sh click [x y]          ľavé tlačidlo; so súradnicami snímky v okne, bez nich v hre na zameriavač
#   play.sh use [x y]            pravé tlačidlo
#   play.sh mine <s>             podrží ľavé tlačidlo;   play.sh aim <s> podrží pravé
#   play.sh scroll <n>           koliesko (záporné = hore)
#   play.sh type <text>          napíše text;   play.sh cmd </príkaz> otvorí chat, pošle príkaz
#   play.sh shot [meno]          snímka do $OUT
#   play.sh film <s> <meno> -- <akcia…>   video 20 sn./s počas akcie + prehľad snímok <meno>_prehlad.png
#   play.sh log [vzor]           chyby z logu;   play.sh stop
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
SELF="$ROOT/tools/review/play.sh"
OUT="${PLAY_OUT:-/tmp/realms-play}"; LOG="$OUT/klient.log"
export DISPLAY="${PLAY_DISPLAY:-:97}"
mkdir -p "$OUT"
win() { xdotool search --onlyvisible --name '^Minecraft' 2>/dev/null | tail -1; }
focus() { local w; w="$(win)"; [ -n "$w" ] || { echo "Klient nebeží." >&2; exit 1; }; xdotool windowfocus --sync "$w" 2>/dev/null || true; }
at() { if [ $# -ge 2 ]; then xdotool mousemove "$1" "$2"; sleep 0.15; fi; }
cmd="${1:-}"; [ $# -gt 0 ] && shift
case "$cmd" in
  start)
    MOD="${1:-economy}"
    [ -z "$(win)" ] || { echo "Klient už beží."; exit 0; }
    command -v xdotool >/dev/null || { apt-get install -y -qq xdotool || { apt-get update -qq && apt-get install -y -qq xdotool; }; } >/dev/null 2>&1 || { echo "Nepodarilo sa nainštalovať xdotool." >&2; exit 1; }
    if [ -d /opt/jdk-25 ]; then export JAVA_HOME=/opt/jdk-25; fi
    export LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe
    mkdir -p "$ROOT/$MOD/run"
    [ -f "$ROOT/$MOD/run/options.txt" ] || { cat "$ROOT/tools/review/options.txt"; echo 'rawMouseInput:false'; } > "$ROOT/$MOD/run/options.txt"
    if [ ! -S "/tmp/.X11-unix/X${DISPLAY#:}" ]; then
      setsid Xvfb "$DISPLAY" -screen 0 1280x720x24 -nolisten tcp >/dev/null 2>&1 & echo $! > "$OUT/xvfb.pid"; sleep 1
    fi
    EXTRA=(); [ "$MOD" != religion ] || EXTRA=(-PvsetkyMody=true)   # Religion = všetkých päť modov naraz, ako u hráča
    cd "$ROOT"; setsid ./gradlew ":$MOD:runClient" "${EXTRA[@]}" --no-parallel --max-workers=2 --console=plain > "$LOG" 2>&1 & echo $! > "$OUT/klient.pid"
    for _ in $(seq 100); do sleep 5; [ -n "$(win)" ] && { sleep 30; xdotool windowsize "$(win)" 1280 720 windowmove "$(win)" 0 0; echo "Klient beží. Log: $LOG"; exit 0; }
      kill -0 "$(cat "$OUT/klient.pid")" 2>/dev/null || { tail -20 "$LOG"; exit 1; }; done
    echo "Klient nenabehol do 500 s, pozri $LOG" >&2; exit 1 ;;
  key) focus; for k in "$@"; do xdotool keydown "$k"; sleep 0.08; xdotool keyup "$k"; sleep 0.12; done ;;
  hold) focus; s="$1"; shift; for k in "$@"; do xdotool keydown "$k"; done; sleep "$s"; for k in "$@"; do xdotool keyup "$k"; done ;;
  look) focus; for _ in $(seq 10); do xdotool mousemove_relative -- "$(( $1 / 10 ))" "$(( $2 / 10 ))"; sleep 0.03; done ;;
  click) focus; at "$@"; xdotool mousedown 1; sleep 0.08; xdotool mouseup 1 ;;
  use) focus; at "$@"; xdotool mousedown 3; sleep 0.08; xdotool mouseup 3 ;;
  mine) focus; xdotool mousedown 1; sleep "$1"; xdotool mouseup 1 ;;
  aim) focus; xdotool mousedown 3; sleep "$1"; xdotool mouseup 3 ;;
  scroll) focus; b=5; n="$1"; [ "$n" -lt 0 ] && { b=4; n=$(( -n )); }; xdotool click --repeat "$n" --delay 60 "$b" ;;
  type) focus; xdotool type --delay 40 -- "$*" ;;
  cmd) focus; "$SELF" key t; sleep 0.4; xdotool type --delay 40 -- "$*"; sleep 0.2; "$SELF" key Return ;;
  shot) f="$OUT/${1:-snimka}.png"; import -window root "$f"; echo "$f" ;;
  film) s="$1"; n="$2"; shift 2; [ "${1:-}" = "--" ] && shift
    ffmpeg -v error -y -f x11grab -framerate 20 -video_size 1280x720 -i "$DISPLAY" -t "$s" -c:v libx264 -preset veryfast -crf 20 -pix_fmt yuv420p "$OUT/$n.mp4" & p=$!
    sleep 0.4; [ $# -gt 0 ] && "$SELF" "$@"; wait "$p"
    ffmpeg -v error -y -i "$OUT/$n.mp4" -vf "fps=8,scale=426:-1,tile=4x4" -frames:v 1 "$OUT/${n}_prehlad.png"; echo "$OUT/$n.mp4 $OUT/${n}_prehlad.png" ;;
  log) grep -nE "${1:-ERROR|FATAL|Exception}" "$LOG" | tail -30 || true ;;
  stop)
    for f in klient xvfb; do if [ -f "$OUT/$f.pid" ]; then p="$(cat "$OUT/$f.pid")"; kill -- "-$p" 2>/dev/null || kill "$p" 2>/dev/null || true; rm -f "$OUT/$f.pid"; fi; done
    w="$(win || true)"; [ -z "$w" ] || xdotool windowkill "$w" || true; echo "Zastavené." ;;
  *) sed -n '2,21p' "$SELF"; exit 1 ;;
esac
