# Stav vývoja (zápis na konci každej session)

## 2026-12-20 – príprava cloudového prostredia (vetva `setup/cloud-dev-env`)
**Stav:** prostredie pripravené a otestované. Ekonomické mechaniky sa neimplementovali (čaká sa na finálne zadanie Fázy 1).

**Overené verzie:** Minecraft 26.1.2 (Mojang: Java 25), NeoForge 26.1.2.130 (najnovšia stabilná pre 26.1.2), ModDevGradle 2.0.151, Gradle 9.2.1 (wrapper overený SHA-256), Temurin JDK 25.0.5.1+2. Pozn.: existuje MC 26.4.1 s NeoForge 26.4.1.x-beta – cieľová verzia sa nemení bez súhlasu.

**Testy:**
- `./gradlew build` – OK, JAR `realms_economy-0.0.1-dev.jar`.
- JUnit `AssetIntegrityTest` – 1/1 OK.
- `./gradlew :economy:runGameTestServer` – „All 2 required tests passed“. Negatívna kontrola: zámerne zlý test zhodil build s exit 1.
- Blockbench headless MCP – 23 nástrojov, model vytvorený, validovaný, exportovaný. `bbmodel_render` v cloude nefunguje (WebGPU/npm cez proxy) → náhľad cez `tools/art/preview_model.py`.
- jdtls 1.64.0 – LSP initialize + go-to-definition OK.
- Context7 – server odpovedá, anonymná kvóta vyčerpaná. Zakladateľ nechce zakladať kľúč → **odstránený**; náhrada: zdrojové kódy Minecraft/NeoForge (sources jar) + docs.neoforged.net (WebFetch, overené dostupné).
- Context Mode 2.2.22 – MCP server v Node 24 funguje, exit kód zachová; **vypnutý** (hooky na všetky nástroje kolidujú s `trim-build.sh`, rýchlo sa meniaci kód, licencia ELv2). Alternatíva: hook + deny pravidlá.
- `trim-build.sh` – opravený, exit kód Gradle sa zachová (otestované 0 aj 1).

**Zmeny:** Gradle multiprojekt + `economy/` kostra, skúšobná pokladnička (`art/economy/`), 4 externé skills (Jahrome907/minecraft-agent-skills @ 24db50c, MIT), 4 projektové skills, `.mcp.json`, `.claude/settings.json`, `scripts/cloud-setup.sh`, `.github/workflows/build.yml`.

**Ďalší krok:** finálne zadanie Fázy 1 → míľnik 1 (mince, účet, účtovná kniha, CB) v novej session.
