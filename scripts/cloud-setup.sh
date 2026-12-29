#!/bin/bash
# REALMS – reprodukovateľný setup cloudového prostredia Claude Code (Anthropic cloud, Ubuntu 24.04 x64).
# Idempotentný: pri opakovanom spustení preskočí, čo už je nainštalované. Všetky sťahovania sú
# pripnuté na verziu a overené SHA-256. Nepoužíva tajné kľúče.
set -euo pipefail

JDK_VER="25.0.5.1+2"
JDK_URL="https://github.com/adoptium/temurin25-binaries/releases/download/jdk-25.0.5.1%2B2/OpenJDK25U-jdk_x64_linux_hotspot_25.0.5.1_2.tar.gz"
JDK_SHA="760f91b22c3efc9bd1b64ff950598231be82928cc807e30691a0e7a2995a62c0"
NODE_VER="v24.24.0"
NODE_SHA="e18f625c59096773a08eabc889e41a9b44a265478ca3ad36441b66f8216dde17"
JDTLS_URL="https://download.eclipse.org/jdtls/milestones/1.64.0/jdt-language-server-1.64.0-202612071418.tar.gz"
JDTLS_SHA="3621cbc4649c676873676bfde8bcf07bf3ed08da19e04bd98ab8aff5debdf6fd"

SUDO=""; [ "$(id -u)" -ne 0 ] && SUDO="sudo"
TMP=$(mktemp -d); trap 'rm -rf "$TMP"' EXIT
CA=/root/.ccr/ca-bundle.crt; [ -f "$CA" ] && export NODE_EXTRA_CA_CERTS="$CA"

fetch() { # url sha dest
  curl -fsSL --retry 3 -o "$3" "$1"
  echo "$2  $3" | sha256sum -c - >/dev/null || { echo "SHA-256 nesedí: $1" >&2; exit 1; }
}

# 1) Java 25 (Temurin) – vyžaduje Minecraft 26.1.2 / NeoForge 26.1.2
if ! /opt/jdk-25/bin/java -version 2>&1 | grep -q "$JDK_VER"; then
  fetch "$JDK_URL" "$JDK_SHA" "$TMP/jdk.tgz"
  $SUDO rm -rf /opt/jdk-25 && $SUDO mkdir -p /opt/jdk-25
  $SUDO tar -xzf "$TMP/jdk.tgz" -C /opt/jdk-25 --strip-components=1
fi

# 2) Node 24 LTS – Context Mode vyžaduje >= 24.15; Blockbench MCP beží na Bun (predinštalovaný)
if ! /opt/node24/bin/node -v 2>/dev/null | grep -q "$NODE_VER"; then
  fetch "https://nodejs.org/dist/$NODE_VER/node-$NODE_VER-linux-x64.tar.xz" "$NODE_SHA" "$TMP/node.tar.xz"
  $SUDO rm -rf /opt/node24 && $SUDO mkdir -p /opt/node24
  $SUDO tar -xJf "$TMP/node.tar.xz" -C /opt/node24 --strip-components=1
fi

# 3) Eclipse JDT Language Server pre plugin jdtls-lsp
if [ ! -f /opt/jdtls/bin/jdtls.py ]; then
  fetch "$JDTLS_URL" "$JDTLS_SHA" "$TMP/jdtls.tgz"
  $SUDO mkdir -p /opt/jdtls && $SUDO tar -xzf "$TMP/jdtls.tgz" -C /opt/jdtls
fi
printf '#!/bin/sh\nexport JAVA_HOME=/opt/jdk-25\nexec python3 /opt/jdtls/bin/jdtls.py "$@"\n' | $SUDO tee /usr/local/bin/jdtls >/dev/null
$SUDO chmod +x /usr/local/bin/jdtls

# 4) Predvolené PATH pre nové shelly (Java 25, Node 24)
$SUDO tee /etc/profile.d/realms.sh >/dev/null <<'PROFILE'
export JAVA_HOME=/opt/jdk-25
export PATH=/opt/jdk-25/bin:/opt/node24/bin:$PATH
PROFILE
for b in java javac; do $SUDO ln -sf /opt/jdk-25/bin/$b /usr/local/bin/$b; done

# 5) jq (hook trim-build.sh)
command -v jq >/dev/null || { $SUDO apt-get update -qq && $SUDO apt-get install -y -qq jq; }

# Hranie klienta v cloude (tools/review/play.sh); bez neho ide všetko ostatné, preto zlyhanie nezastaví setup
command -v xdotool >/dev/null || { $SUDO apt-get install -y -qq xdotool || { $SUDO apt-get update -qq && $SUDO apt-get install -y -qq xdotool; }; } || echo "Upozornenie: xdotool sa nenainštaloval." >&2

# 6) Zahriatie cache Gradle/NeoForge (ak je repozitár už naklonovaný), aby prvý build v session bol rýchly
REPO="${REALMS_REPO:-$(cd "$(dirname "$0")/.." 2>/dev/null && pwd)}"
if [ -x "$REPO/gradlew" ]; then
  (cd "$REPO" && JAVA_HOME=/opt/jdk-25 ./gradlew --console=plain -q :economy:compileJava >/dev/null 2>&1) || echo "Upozornenie: zahriatie Gradle zlyhalo (nie je kritické)." >&2
fi

echo "REALMS setup OK: $(/opt/jdk-25/bin/java -version 2>&1 | grep -v Picked | head -1); node $(/opt/node24/bin/node -v); jdtls $(ls /opt/jdtls/plugins | grep -o 'org.eclipse.jdt.ls.core_[0-9.]*' | head -1)"
