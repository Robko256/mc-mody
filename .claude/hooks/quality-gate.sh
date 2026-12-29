#!/bin/bash
# PreToolUse hook: pri `git commit` pripomenie kontrolu očami hráča, len ak sa menil vzhľad, pohyb, okno alebo moc
# a od zmeny nevznikla žiadna snímka z hry. Nič nespúšťa ani neblokuje; dokumenty a testy ho nezaujímajú.
# Bez hookov (vlákna projektu ich nenačítajú): .claude/hooks/quality-gate.sh --check pred commitom, vypíše to isté ako text.
CHECK=""; [ "${1:-}" = "--check" ] && CHECK=1
quiet() { if [ -n "$CHECK" ]; then echo "Kontrola kvality: v poriadku."; else echo "{}"; fi; exit 0; }
if [ -z "$CHECK" ]; then
input=$(cat)
cmd=$(printf '%s' "$input" | jq -r '.tool_input.command // empty')
[[ "$cmd" =~ (^|[^[:alnum:]_-])git([[:space:]]+-C[[:space:]]+[^[:space:]]+)?[[:space:]]+commit([[:space:]]|$) ]] || quiet
fi
cd "$(dirname "${BASH_SOURCE[0]}")/../.." 2>/dev/null || quiet
files=$(git -c core.quotePath=false status --porcelain --untracked-files=all 2>/dev/null | cut -c4- | sed 's/.* -> //')
pick() { printf '%s\n' "$files" | grep -E "$1" | grep -vE '/(test|review|gametest)/'; }
anim=$(pick '/(player_)?animations/.*\.json$|\.animation\.json$|^tools/art/motion/|/client/motion/')
ui=$(pick '/client/ui/|Screen\.java$|Hud[A-Za-z]*\.java$|/client/HubPages')
model=$(pick '/assets/[^/]+/(models|textures|geckolib)/|\.bbmodel$|Renderer\.java$')
play=$(pick '^elite/src/main/java/.*/(reign|arts|necro|dimen|phantom|judge|architect|beast)/|Service\.java$')
all=$(printf '%s\n' "$anim" "$ui" "$model" "$play" | sed '/^$/d' | sort -u)
[ -n "$all" ] || quiet
# Najnovšia snímka z hry (snímkové scény alebo hranie) novšia než všetky zmenené súbory = nič nepripomínaj.
shot=$(find */build/review-captures "${PLAY_OUT:-/tmp/realms-play}" -name '*.png' -printf '%T@ %p\n' 2>/dev/null | sort -n | tail -1 | cut -d' ' -f2-)
stale=""
while IFS= read -r f; do [ -e "$f" ] && { [ -z "$shot" ] || [ "$f" -nt "$shot" ]; } && { stale=1; break; }; done <<< "$all"
[ -n "$stale" ] || quiet
msg="Kontrola kvality: od poslednej zmeny nie je snímka z hry."
[ -n "$anim" ] && msg+=" Animácia: prezri priebeh po snímkach (realms-animation-direction)."
[ -n "$ui" ] && msg+=" Okno: mierka 2 a 3, spočítaj kliky (realms-ux)."
[ -n "$model" ] && msg+=" Model: pohľad z hry vedľa hráča (realms-vizualny-styl)."
[ -n "$play" ] && msg+=" Mechanika: zahraj ju ako hráč (realms-playtesting)."
msg+=" Urob len to, čo sa zmeny týka, alebo do docs/dev/stav.md napíš, čo je neoverené."
[ -n "$CHECK" ] && { echo "$msg"; exit 0; }
jq -n --arg m "$msg" '{hookSpecificOutput:{hookEventName:"PreToolUse",additionalContext:$m}}'
