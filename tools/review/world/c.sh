#!/usr/bin/env bash
# c.sh "<riadky>" [sekúnd]: pošle príkazy bežiacemu klientovi (cmd, kam, fov, dohlad, wait, shot, vyska, reload, koniec) a vypíše odpovede.
D="${SVET_DIR:-/tmp/w}"; n=$(wc -l < "$D/out.txt"); id=k$RANDOM
printf '%s\nshot %s\n' "$1" "$id" >> "$D/cmd.txt"
for _ in $(seq "${2:-50}"); do sleep 1; grep -q "shot $id" "$D/out.txt" && break; done
rm -f "$D/foto/$id.png"; tail -n +$((n+1)) "$D/out.txt" | grep -v "$id" | cut -c1-260
