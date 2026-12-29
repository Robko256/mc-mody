#!/bin/bash
# Spustí headless Blockbench MCP (stdio) z pripnutého commitu. Bez desktopového Blockbenchu.
# Licencia nástroja: GPL-3.0 (len vývojový nástroj, nie je súčasťou JAR-u modu).
set -euo pipefail
REV=e6d0faeb2cee251b9ef2f9e99fe70c0a3cdeedbb  # v1.11.0
DIR="${REALMS_TOOLS_DIR:-$HOME/.cache/realms-tools}/blockbench-mcp-$REV"
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
if [ ! -f "$DIR/.ready" ]; then
  mkdir -p "$(dirname "$DIR")"
  rm -rf "$DIR.tmp"
  git clone -q https://github.com/jasonjgardner/blockbench-mcp-plugin "$DIR.tmp" >&2
  git -C "$DIR.tmp" checkout -q "$REV" >&2
  (cd "$DIR.tmp" && bun install --frozen-lockfile --production >&2)
  rm -rf "$DIR" && mv "$DIR.tmp" "$DIR" && touch "$DIR/.ready"
fi
# Bez MCP (vlákna projektu ho nenačítajú): tools/mcp/blockbench.sh call <nástroj> '<json>'
if [ "${1:-}" = call ]; then shift; exec bun run "$DIR/headless/call.ts" --root "$ROOT" "$@"; fi
exec bun run "$DIR/headless/index.ts" --root "$ROOT" "$@"
