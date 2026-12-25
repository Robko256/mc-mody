# mc-mody (REALMS)

Súkromné Minecraft módy zakladateľa (Šimon). Zakladateľ je kreatívny riaditeľ a tester, neprogramuje ani nemodeluje. Komunikácia po slovensky, stručne.

## Stav
- **Investičná spoločnosť** (docs/economy/41 bod 2.5 a 42; emisie dlhopisov, sporenie zo mzdy, pobočky v cudzích mestách, vlastné peniaze vo fondoch): PR 36, zlučuje sa po PR 29.
- **Prepočet čísel, mzdy a finančný sektor** (docs/economy/37–41, herný rok = 56 dní; mzdy podľa vzdelania a trhu práce, základná mzda mesta 240 €, pevné sumy × cenová hladina mesta `core/PriceLevel`; úvery domácností a firiem NPC, poistenie k úveru a firiem) v main. Emisie dlhopisov a sporenie zo mzdy vo vetve `claude/project-thread-1iz2qz`.
- **Economy uzavretá na prvé hranie** (docs/economy/36) v main.
- Aktuálne: **Economy (MAGNÁT)** – **Fáza 2, míľnik 1** (burza, 5 fondov, investičná spoločnosť, firmy na burze, zmena formy, docs/economy/30) v main; **míľnik 2** (poisťovňa, holding, úverový register s úvermi, obchod medzi mestami, docs/economy/31) v main. **Míľnik 3** (predajňa, trhovisko hráča, udalosti, dodávka vopred, zmluvný stôl, docs/economy/33) v main. **Míľnik 4** (noviny, magnáti, prevzatie firiem, šachový stôl, cisárska pečať, docs/economy/34) v main. **Míľnik 5** (private equity, hedge, infraštruktúra, dlhopisy, nebankovka, exekútor, audítor, stopy po podvodoch, docs/economy/35) v main. Fáza 1 hotová: míľniky 1–2 (peniaze, banka), Firmy (docs/economy/24), mena € (docs/economy/25) a míľnik 3 (trh v meste, trhovisko, mestská nástenka, docs/economy/27) a NPC ekonomika (docs/economy/26) v main; banka hráča (docs/economy/29) tiež. Od 21.12. mena **€ bez krytia, bankovky 1/10/100 €, žiadne mince**, ceny v celých eurách. Budova CB (stavia sa sama, funkčné bloky, docs/economy/23) a stavby podnikov (docs/economy/37) v main. Ďalšie míľniky len podľa zadania zakladateľa.
- **Civilization** (mod `realms_civilization`, `civilization/`): od 23. 12. beží naplno, ruší poradie „najprv Economy“. C1 Založenie osady (docs/civilization/12), koncept a poradie míľnikov (docs/civilization/13), zamerania miest a bloky `city_*` (docs/civilization/15). C2 Staviteľ a prvý dom (docs/civilization/16), C3 Práca a jedlo (docs/civilization/17), cesty, infraštruktúra a štýl Hlavné mesto (docs/civilization/18) v main cez PR 33. C4 Ľudia a rodiny (docs/civilization/19) v main. C5 Remeslá, kuriéri a priority (docs/civilization/20) v main. C6 Peniaze osady (docs/civilization/21) v main. C7 Mesto a správa (docs/civilization/22) v main. Podsvetie P2: kamenný palác, tajomstvá, tanec cez GeckoLib (docs/civilization/23) v main. Podsvetie P3: látky, návyk, gangy a zákon (docs/civilization/24) v main. C8 Viac sídiel (docs/civilization/25). C9 háčiky pre ďalšie mody (docs/civilization/26): 5 inštitúcií, rozhranie `sk.realms.civilization.api`, prepojenie s Governance; tým je Civilization podľa plánu hotová. Ostatné moduly (Religion, Maritime, Magic, World) neskôr.
- **Čas ekonomiky a podnikateľský zápisník** (docs/economy/43): spánok posúva ekonomiku, `/pretoc <dni>`, kláves B. Čas vždy cez `EconomyService.time/day`, nie `getGameTime`.
- Governance: mod `governance/` (`realms_governance`, závisí od Economy); pravidlá a míľniky G1–G7 `docs/governance/03`, G1 štát a ústava `docs/governance/04`, G2 politika `docs/governance/05`, G3 dane, rozpočet a súd `docs/governance/06`, G4 korupcia `docs/governance/07`, G5 svet a majetok štátu `docs/governance/08`, G6 krízy a moc `docs/governance/09`, G7 mapa a vojna `docs/governance/10`.
- **Sprievodca v hre a opravy z prvého herného testu** (24. 12.): `docs/economy/43` (čas, zápisník) a `docs/economy/44` (sprievodca `sk.realms.economy.guide`, pečať, banka, výbava firmy); ďalší mod pridá kapitolu cez `Guide.add`.
- **Kontrola Civilization a Governance** (24. 12., hranie skriptom v obyčajnom svete, nálezy a otvorené rozhodnutia): `docs/dev/kontrola-civ-gov.md`.
- **Živé budovy** (24. 12., docs/economy/45): nábytok s funkciou (`content/Fittings`), prevádzka a návštevníci (`world/VenueLife`), prístup a PIN (`world/VenueAccess`, `FittingService`). Kritérium zakladateľa pre všetko ďalšie: komplexné, ale ľahké na pochopenie bez návodov zvonka.
- **Ďalší krok a hlavné menu** (24. 12., docs/economy/46): `world/GuideTrack` + `client/GuideHudLayer` (jeden krok na obrazovke), `Guide.Step.at/opens`, `Guide.Chapter.after` (odomykanie), kláves B = hlavné menu (`HubScreen`, cudzí mod cez `HubService.add`). Každá nová mechanika musí mať krok v sprievodcovi.
- **Opravy z hrania skriptom** (24. 12., docs/economy/47): výstrahy firmy (`HubService.alerts`), chýbajúci materiál stavby a rady v prehľade osady, `world/Seats`, seno v stavbách zadarmo. Hranie: `REVIEW_SCENE=kontrola` (economy), `REVIEW_SCENE=hranie` (civilization, týždeň s Governance, asi 9 minút).
- **Kreditné karty** (24. 12., docs/economy/48): zlatá a platinová karta majú úverový rámec (`CreditBook.cardDraw`, `Loan.card`), hranie `REVIEW_SCENE=karta`. NPC mesto dostane peniaze hneď po vzniku sveta (`NpcEconomy.seedNow`).
- **Osada, mesto a štát** (24. 12., docs/civilization/27): štát platí osadám diel rozpočtu (`Fiscal.Town`, `Budget.Flow.STATE`), vklad štátu z pokladnice osady (`GovernanceApi.setPurse`), mesto nesie meno osady (`economy/api/CityApi`), zariadenie stavieb (`civilization/world/Furnishings`).
- **Guvernér radí a vlastný plagát** (24. 12., docs/economy/49): záložka Rada (`CentralSnapshot.Advice`), plagát predajne klikom na tabuľu (`PowerService.aboutBoard`, `Shop.posterUntil`).
- **Spoločný človek** (25. 12., docs/economy/50): balík `sk.realms.economy.mind` – povaha, emócie, pamäť, vzťahy a ponuka moci pre obyvateľov, mešťanov, magnátov aj politikov (`Folk` adresár, `Minds` rozhranie). Nový druh NPC pridaj cez `Folk.add`, zážitok cez `Minds.happen`; ľuďom nevytváraj vlastné nálady bokom.
- Posledný stav session: `docs/dev/stav.md` (prečítaj na začiatku, aktualizuj na konci).

## Kde je čo
- **Elita – Dimenzionista a Astrál (25. 12.)**: `docs/magic/elite/dimensionist.md`, `docs/magic/elite/astral.md`. Jedna spoločná dimenzia s individuálnymi rezidenciami, Dimenzionista nevytvára nové dimenzie za behu, prepája existujúce svety vrátane overených modových; podrobnosti a kandidáti modpacku v návrhu. Bez implementácie iba na základe zápisu.
- **Magic / Elita – koncepčný zápis (25. 12.)**: `docs/magic/elite/necromancer.md` – Nekromant, vlastné Podsvetie, regulovaná armáda vanilla typov nemŕtvych bez oživovania Civilization NPC, Kosa smrti. Ostatné mechanické detaily sú návrh; nezačínať implementáciu len z tohto záznamu.
- Rozhodnutia Economy: skill `economy-kontext`. Plné `docs/economy/01–19` čítaj **len keď skill nestačí**, len konkrétny súbor.
- Plán Fázy 1: `docs/economy/17-prva-verzia.md`. Roadmap: `docs/00-roadmap.md`.
- Skills podľa úlohy (nenačítavaj všetky): `realms-architektura`, `realms-vizualny-styl`, `realms-bezpecnost-vykon`, `realms-rozhrania`, `minecraft-modding`, `minecraft-testing`, `minecraft-resource-pack`, `minecraft-ci-release`.
- Kód: `economy/` (mod `realms_economy`, balík `sk.realms.economy`), `civilization/` (mod `realms_civilization`, balík `sk.realms.civilization`), `governance/` (mod `realms_governance`). Modely: `art/`. Nástroje: `tools/`, `scripts/cloud-setup.sh`.

## Technika
- Minecraft 26.1.2, NeoForge 26.1.2.130, Java 25 (Temurin, `/opt/jdk-25`), Gradle 9.2.1 wrapper, ModDevGradle 2.0.151. Cieľovú verziu MC nemeň bez súhlasu zakladateľa.
- Príkazy: `./gradlew build` (JAR + JUnit), `./gradlew :economy:runGameTestServer` (GameTesty, exit ≠ 0 pri zlyhaní).
- API Minecraftu/NeoForge over v zdrojoch (`economy/build/moddev/artifacts/*-sources.jar`, NeoForge `~/.gradle/caches/modules-2/**/neoforge-*-sources.jar` cez unzip/grep) a na docs.neoforged.net (WebFetch), nie z pamäti. Context7 sa nepoužíva (vyžaduje kľúč).
- Výkon: prepočty raz za herný deň v dávke, 7-dňové raz za 7 dní, nič pri vypnutej hre, server autoritatívny, žiadne vynútene načítané chunky. Cieľový stroj MacBook Air M4.
- Peniaze a zmluvy sú dátové záznamy (jedna účtovná kniha), predmety sú len kópie – ochrana proti duplikácii.

## Pravidlá práce
- **Povinná kvalita 3D modelov vo VŠETKÝCH moduloch**: pred každou tvorbou alebo úpravou vizuálneho aktíva načítaj a dodrž `.claude/skills/realms-vizualny-styl/SKILL.md`. Funkčný kód s povrchným modelom nie je dokončená mechanika. Žiadny univerzálny limit 12 kociek ani generické pretextúrované hranoly pre komplexné aktíva; členenie Basic/Functional/Signature, pôvodná detailná 3D geometria a pixel-art textúry, vizuálna iterácia, editovateľné zdroje, náhľady z reálnej hry a overenie výkonu podľa potreby. Platí pre súčasné aj budúce moduly a pri redizajnoch existujúcich modelov. Dočasný placeholder označ a neschvaľuj ako hotové aktívum. Pri Signature vyžaduj vizuálne schválenie zakladateľa.
- Jeden míľnik = jedna session. Na začiatku plan mode, na konci zápis do `docs/dev/stav.md` (stav, testy, zmeny, ďalší krok).
- Malé kroky: napíš, zbuilduj, otestuj (JUnit/GameTest). Zakladateľ schvaľuje vizuál a mechaniky cez artefakt so skutočnými screenshotmi z hry (`docs/dev/review-workflow.md`, `tools/review/`), v hre testuje len hrateľné míľniky. Žiadna samostatná review aplikácia.
- Neimplementuj veci z Fázy 2/3, kým nie sú v zadaní.
- Nové rozhodnutia zakladateľa zapisuj do `docs/economy/` (Dohodnuté vs. Návrh).
- **UI je povinne jednotné**: každá obrazovka dedí zo spoločného rámca `economy/.../client/ui/` (dnes `FramedScreen`), vzhľad sa mení len tam. Žiadne vlastné pozadia/tlačidlá na obrazovke, žiadne výbery šípkami. Pravidlá a zvolený smer: `docs/economy/28-ui-system.md`.
- Výstup Gradle skracuje hook na 80 riadkov a vypíše `[trim-build] gradle exit code`; plný log `/tmp/realms-gradle-last.log` čítaj len cez grep/tail.
- Externé nástroje len pripnuté verzie s overenou licenciou. Žiadne tajné kľúče v repozitári.

# Compact instructions
Pri kompaktovaní zachovaj: aktuálny míľnik, zmenené súbory, otvorené chyby buildu, rozhodnutia zakladateľa z tejto session.
