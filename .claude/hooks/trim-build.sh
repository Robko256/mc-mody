#!/bin/bash
# Skráti výstup Gradle buildu/testov na posledných 80 riadkov, aby nežral tokeny.
input=$(cat)
cmd=$(echo "$input" | jq -r '.tool_input.command')
if [[ "$cmd" =~ ^(\./gradlew|gradle)[[:space:]] ]] && [[ "$cmd" != *"|"* ]]; then
  filtered="$cmd 2>&1 | tail -n 80"
  echo "$input" | jq --arg c "$filtered" '{hookSpecificOutput:{hookEventName:"PreToolUse",updatedInput:(.tool_input + {command:$c})}}'
else
  echo "{}"
fi
