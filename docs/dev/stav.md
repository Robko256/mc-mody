# Stav vývoja (zápis na konci každej session)

## 2026-12-20 – vizuálne schvaľovanie bez spúšťania hry (vetva `claude/project-thread-9mmaof`)
**Stav:** hotové. Zakladateľ zrušil samostatnú „Review Studio“ aplikáciu; ostáva len artefakt v Claude ([postup](review-workflow.md)).
**Zmeny:** `client/review/ReviewCapture.java` (automatické screenshoty z reálneho klienta, len s `realms.review.capture`), run `reviewCapture` + `tools/review/capture.sh` (Xvfb), `tools/review/artifact.py`, `economy/review/ids.json`, `ReviewDataExportTest` (čísla výkupu a scenár hráča), GameTest XML report, predvolené pravidlá výkupu presunuté do `BuybackRule` (config ich len používa).
**Testy:** JUnit 25/25, GameTest 7/7, snímanie 20 screenshotov bez chýb.
**Opravené podľa screenshotov (pripomienka zakladateľa „text netextuje“):** kratšie texty výkupu, tlačidiel výberu a odmietnutí, tlačidlá výberu posunuté pod nadpis, správa o výsledku len v ľavom stĺpci; každý dynamický text sa pri nedostatku miesta skráti s „…“ (`CounterScreen.text`).
**Doplnené:** lapis vyradený z výkupu (zlúčené z PR #2); anglické texty – mena „fl.“ (florin), percentá podľa jazyka, kratšie texty; screenshoty v SK aj EN. Zakladateľ: „inak som spoko“ – míľnik 1 vizuálne schválený.
**Ďalší krok:** zlúčiť PR #2 a #3, potom míľnik 2 podľa zadania.

## 2026-12-20 – Fáza 1, míľnik 1: peniaze a finančný základ (vetva `claude/project-thread-4krjzk`)
**Stav:** hotové a otestované automaticky; čaká na herný test zakladateľa ([návod](test-milnik-1.md)). Rozhodnutia a návrhy: [docs/economy/20](../economy/20-milnik-1-peniaze.md).

**Implementované:** mena zlatý (zl.); mince 1/10/100 zl. (originálne textúry); jedna podvojná účtovná kniha s históriou, ID požiadaviek a invariantom súčet = 0; účty hráča (automaticky), firmy/banky/domácnosti pripravené; centrálna banka (emisný účet, hotovosť v obehu, pokladnica sveta, sadzba, úvery bankám ako API); výkup diamantov a smaragdov (lapis zakladateľ zamietol 20.12.) s limitom na 7 dní a klesajúcou cenou; pokladňa CB (blok cez headless Blockbench, recept, obrazovka: zostatok, výpis, vklad, výber, výkup); SavedData s verziou schémy; denník ekonomických udalostí + `EconomicEventPosted` pre budúcu nástenku/noviny; serverový config s ilustračnými hodnotami.

**Testy:**
- JUnit 23/23 (kniha, CB, výkup a limity, falošné mince, úvery, denná/7-dňová dávka, NBT uloženie/načítanie, aktíva a preklady).
- GameTesty 7/7 (`./gradlew :economy:runGameTestServer`): výkup → výber → vklad, neúspešné transakcie, odmietnutie nevydaných mincí, menu pokladne (dvojklik, vrátenie predmetu, mimo dosahu), uloženie na disk a nové načítanie.
- `./gradlew build` OK, JAR `economy/build/libs/realms_economy-0.0.1-dev.jar`.
- Neoverené automaticky: vykreslenie obrazovky na klientovi (v cloude nie je displej) – overí zakladateľ.

**Známe obmedzenia:** sadzba CB sa zatiaľ nemení (chýba trh/košík); hotovosť sa vyberá priamo v pokladni CB (dočasne, kým nevzniknú banky a bankomaty); mince získané mimo hry (/give) sa dajú vložiť, kým nepresiahnu hotovosť v obehu.

**Ďalší krok:** po hernom teste míľnik 2 Fázy 1 (podľa zadania zakladateľa – napr. NPC banka, pobočka, bankomat, terminál).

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
