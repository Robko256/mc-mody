---
name: realms-architektura
description: Architektúra REALMS a integrácia 7 modov (Economy, Civilization, Governance, Religion, Maritime, Magic, World). Použi pri štruktúre kódu, novom module, API medzi modmi alebo vlastníctve dát.
---

# REALMS – architektúra

## Repozitár
- Gradle multiprojekt, jeden wrapper. Každý mod = podpriečinok (`economy/`, neskôr `civilization/`…) s vlastným `build.gradle`, `gradle.properties` (mod_id, verzia) a JAR-om.
- Spoločné verzie len v koreňovom `gradle.properties` (minecraft_version, neo_version). Mod ID: `realms_<modul>`, balík `sk.realms.<modul>`.
- Editovateľné modely `art/<modul>/*.bbmodel`, exporty v `<modul>/src/main/resources/assets/realms_<modul>/`.

## Pravidlá hraníc (docs/01-module-boundaries-and-ai-workflow.md)
- Každý mod sa spustí sám. Žiadna povinná závislosť medzi modmi; integrácia len `optional` v `neoforge.mods.toml` + kontrola `ModList.get().isLoaded(...)`.
- Jeden zdroj pravdy pre každý stav: Economy = peniaze, účty, ceny, zmluvy, firmy, kataster. Civilization = obyvatelia, výroba, stavby, fyzické zásoby. Governance = pravidlá, dane (platby vykoná Economy). Ostatné podľa matice v docs/01.
- Integračné API: malé Java rozhrania v balíku `sk.realms.<modul>.api` (stabilné ID, čas, udalosti). Druhý mod volá API, nikdy nečíta cudzie SavedData priamo. Fallback bez druhého modu musí byť vymeniteľný, nie paralelný systém.
- Stabilné identifikátory: UUID pre mesto, inštitúciu, firmu, účet, zásielku. Herný čas: herný deň = 20 min (24000 tickov).

## Kód
- Server autoritatívny: logika v `ServerLevel`/`MinecraftServer` kontexte; klient len zobrazuje a posiela požiadavky (payloady validované na serveri).
- Perzistencia: `SavedData` s Codec + verzia schémy + migrácia; žiadny stav v statických poliach.
- Simulácia: dávka raz za herný deň/7 dní cez server tick s rozpočtom (pozri skill `realms-bezpecnost-vykon`).
- Registrácie cez `DeferredRegister`; dev/test obsah v balíku `dev`.
- Testy: čistá logika bez Minecraftu → JUnit (`src/test`), interakcia so svetom → GameTest (`data/<modid>/test_instance/` + `TEST_FUNCTION`).

## Overovanie API
Minecraft 26.1 premenoval napr. `ResourceLocation` → `Identifier`. Názvy tried over v `economy/build/moddev/artifacts/minecraft-patched-*-sources.jar` (unzip -p, grep) a NeoForge sources jar v `~/.gradle/caches/modules-2/`, doplnkovo docs.neoforged.net cez WebFetch. Nie z pamäti.
