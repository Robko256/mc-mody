# REALMS – vizuálne schvaľovanie vývoja mimo hry
20. 12. 2026

## Dohodnuté (zakladateľ, 20. 12. 2026)
- Zakladateľ nespúšťa Minecraft kvôli každému modelu, predmetu, obrazovke ani mechanike. Hrá až ucelené hrateľné míľniky.
- **Žiadna samostatná aplikácia, hosting, dashboard ani platforma.** Výsledky dostáva ako vizuálny artefakt priamo v Claude (interaktívne HTML: rendery/screenshoty, ukážky GUI, mechaniky). Prioritou je programovanie modov, nie nástroj na ich prezentáciu.
- Každý prvok má ID (napr. `EC-B01`, `EC-GUI01.5`, `EC-M01`), pripomienky píše ako „EC-GUI01.5 – text sa nezmestí“.

## Postup pri každom míľniku
1. Najprv vizuál/mechanika, potom pripomienky, úprava, testy, hrateľný build.
2. `./gradlew build` a `./gradlew :economy:runGameTestServer` (JUnit + GameTest; GameTest zapisuje XML do `build/test-results/gametest`).
3. `tools/review/capture.sh [modul] ["sk_sk en_us"]` – **skutočné screenshoty z Minecraft klienta v cloude** (Xvfb + Mesa llvmpipe, ~1 min). Scenár je v `client/review/ReviewCapture.java`: každý blok modu z 5 strán, predmety v inventári, obrazovky v stavoch vyvolaných skutočnými tlačidlami. Beží len s vlastnosťou `realms.review.capture` (run `reviewCapture`), v hre nikdy. Snímky sa robia v slovenčine aj angličtine (`build/review-captures/<jazyk>/`).
4. `python3 -I tools/review/artifact.py economy "<názov>" /mnt/project-files/<modul>/<milnik>/nahlad-z-hry.html` → jeden HTML súbor, ktorý sa vytvorí ako artefakt v Claude (súkromný, nič sa nezverejňuje).
5. ID prvkov: `<modul>/review/ids.json` (nový blok/predmet/obrazovka/mechanika = nové ID, existujúce sa nemenia).
6. Čísla mechaník berie artefakt z testu `ReviewDataExportTest` (rovnaký kód ako v hre, žiadna druhá simulácia v JS).

7. Hranie rukou v tom istom klientovi (klávesy, myš, video): `tools/review/play.sh`, postup a hodnotenie v skille `realms-playtesting`.

## Obmedzenia
Screenshoty sú zo skutočného klienta, ale so softvérovým vykreslením: nepreukazujú FPS na MacBooku, zvuk, animácie ani multiplayer. Tie sa overujú v hre pri hrateľnom míľniku.
