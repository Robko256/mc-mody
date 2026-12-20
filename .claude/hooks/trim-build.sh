#!/bin/bash
# PreToolUse hook: skráti výstup Gradle na posledných 80 riadkov, aby nežral tokeny.
# Plný log ostane v /tmp/realms-gradle-last.log (čítať cez grep/tail, nie celý).
# Návratový kód Gradle sa ZACHOVÁ (predtým ho `| tail` prepísal na 0) a vypíše sa na konci.
input=$(cat)
cmd=$(printf '%s' "$input" | jq -r '.tool_input.command // empty')
if [[ "$cmd" =~ ^(\./gradlew|gradle)([[:space:]]|$) ]] && [[ "$cmd" != *"|"* ]] && [[ "$cmd" != *">"* ]]; then
  log=/tmp/realms-gradle-last.log
  wrapped="( $cmd ) > $log 2>&1; rc=\$?; tail -n 80 $log; echo \"[trim-build] gradle exit code: \$rc (plný log: $log)\"; exit \$rc"
  printf '%s' "$input" | jq --arg c "$wrapped" '{hookSpecificOutput:{hookEventName:"PreToolUse",updatedInput:(.tool_input + {command:$c})}}'
else
  echo "{}"
fi
