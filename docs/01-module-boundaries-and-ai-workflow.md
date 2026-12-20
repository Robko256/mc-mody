# MC Módy – rozdelenie modulov a AI práce (návrh)
20. 12. 2026. **Pracovný návrh na odsúhlasenie.** Nemení už potvrdené poradie, nepovažovať návrh prideľovania AI za rozhodnutie zakladateľa. Bez implementácie. Podrobné koncepcie neskorších modov ešte navrhnúť samostatne.

## Vlastníctvo systémov
Jeden autoritatívny zdroj pravdy pre každý stav. Samostatne spustiteľné moduly + voliteľná integrácia. Mod vlastní vlastné dáta a zodpovednosť; ostatné sa pripájajú cez rozhrania a udalosti, nevedú duplicitné zostatky/občanov/objekty. Dočasný standalone fallback musí byť vymeniteľný alebo migratovateľný, nie druhý paralelný systém. Presné API po audite skutočného Economy kódu.

| Mod | Vlastní / implementuje | Prijíma pri integrácii |
|---|---|---|
| Economy | mena, účty, zostatky, platby, účtovné knihy, podniky a právne formy, kataster a vlastnícke transakcie/nájmy, ceny, objednávky, úvery, fondy, poistenie, abstraktný externý trh | produkcia, práca, fyzický majetok a stav z Civilization; politika Governance; plavby Maritime; vonkajšie mestá World |
| Civilization | občania a domácnosti, demografia, zdravie, fyzická osada, pracoviská a kompetencie, výroba a kapacita, plánovanie a stavby, vzdelávanie, základné mestské služby, fyzické zásoby, lokálna publikácia (voliteľná), vnútromestská prevádzka | Economy finance a kataster; Governance pravidlá; Religion viera; Magic schopnosti; Maritime prístavné pracoviská; World pôvod/druhy |
| Governance | štáty a členstvo, právomoci, zákony, dane a verejné politiky (Economy vykonáva platby), povolenia, diplomatické dohody, spoločný trh, organizácie, politické inštitúcie a fiktívne abstraktné konflikty; žiadne povinné zosadenie zakladateľa | mestská populácia a fyzické územie, rozpočty a vlastníctvo, zahraniční účastníci |
| Religion | viera, doktrína, cirkev/kult, veriaci, duchovné hierarchie, obrady, božstvá, náboženské udalosti | chrámy/fyzické pracoviská, cirkevný majetok, zákonné postavenie; Magic môže implementovať nadprirodzený účinok |
| Maritime | lode, posádka/prevádzka, riadenie plavby, príchod lode, námorná trasa a stav cestovania; abstraktná plavba mimo hráča | prístav/lodenica/trvalá fyzická infraštruktúra Civilization; vlastníctvo, cena, náklad a objednávky Economy; hranice Governance; geografia World |
| Magic | mág, schopnosti, mana/obmedzenia, artefakty, školenie magických zručností, nadprirodzené účinky, pravidlá mágie a inštitúcií | NPC kvalifikácia a kampus Civilization; predaj Economy; praktiky a božstvá Religion; lokality World |
| World | procedurálne zrodenie regiónov/osád a ich identity, fiktívne kultúry a druhy, terén/lokality/ruiny, objaviteľné fyzické cudzie civilizácie | používa existujúcu populáciu a stavebný systém, ekonomické subjekty, politické a náboženské pravidlá a ďalšie moduly; neimplementuje ich znova |

## Hraničné mechaniky – príklady
- Pracovné miesto a konkrétny NPC (Civilization) vs zmluva, mzda a zostatok (Economy), pracovné normy (Governance).
- Škola a učiteľ (Civilization), financovanie a štipendium (Economy vykoná, Governance politika), magické predmety/schopnosti (Magic).
- Budova/parcela/stav a staviteľ (Civilization), právny záznam vlastníctva, nájom, hypotéka, stavebná zákazka (Economy), povolenia a dane (Governance).
- Nemocnica, kapacita lekárov a zdravotný stav (Civilization), platby a krytie poistky (Economy), model verejného financovania (Governance), nadprirodzené liečiteľstvo (Magic).
- Geológ a ťažená fyzická surovina (Civilization), predaj/cena a centrálna banka (Economy), ťažobné pravidlo (Governance); diamanty/smaragdy výhradne manuálne hráčmi podľa schváleného smeru; World prípadne neskoršie lokality.
- Prístavné stavby (Civilization), lode a plavba (Maritime), finančné transakcie a nákladový kontrakt (Economy), clá (Governance), svetové regióny a lokality (World).
- Kostol (Civilization), viera a duchovní (Religion), majetok/dary (Economy), zákonný rámec (Governance), reálne fantasy božské zásahy ako schopnosti/efekty (Magic po dohode s Religion).
- Noviny: voliteľný výstup v Civilization, správy pochádzajú z vlastníkov udalostí (Economy/Governance/World/ostatné), voliteľné vydavateľstvo v Economy. Žiadny ôsmy mod teraz.
- Politické územie a oprávnenia (Governance) nie sú totožné s fyzickými parcelami (Civilization) a katastrom (Economy). V singleplayer predvolená kontrola zakladateľa ostáva. Detail neskôr.
- Spoločné rozhranie zdieľa stabilné ID, čas, udalosti a explicitné transakčné hranice. Bez veľkého nového povinného modulu len kvôli abstrakcii, nepísať konkrétne API bez auditu.

## Návrh prideľovania koncepcie medzi asistenty
Praktické rozhodnutie na základe kontinuity a skúsenosti zakladateľa, nie objektívny benchmark schopností AI. Zakladateľ je kreatívny riaditeľ a schvaľuje konečné rozhodnutia.
| Mod | Vedúci koncepcie (návrh) | Druhý pohľad |
|---|---|---|
| Economy | Claude (už rozpracovaný detailný ekonomický dizajn) | ChatGPT audit konzistencie a integrácií |
| Civilization | ChatGPT (už rozpracovaný dizajn, kontinuita) | Claude kritika hrateľnosti/technickej uskutočniteľnosti |
| Governance | ChatGPT (väzba na Civilization, politické systémy a inštitúcie) | Claude ekonomické/právne dôsledky v hre |
| Religion | ChatGPT (kontinuita spoločnosti, inštitúcie, lore a sandbox) | Claude pravidlá a balans |
| Maritime | Claude (návrh fyzickej mechaniky a technické hranice) | ChatGPT herná hĺbka a integrácia Economy/Civilization |
| Magic | ChatGPT (koncepčný fantasy progres a pravidlá) | Claude technika a vyváženie; presnú rolu možno vymeniť podľa relevantných výsledkov |
| World | ChatGPT koncepcia + Claude technická architektúra generovania; až po predchádzajúcich moduloch | Spoločný audit rozhraní |
- Implementácia: Claude Code ako predvolený implementátor podľa zakladateľovho pracovného postupu; Codex na samostatné ohraničené úlohy, audit, testy a opravy. Pri každej úlohe jeden primárny autor, review druhým nástrojom; nechať GitHub dokumentáciu autoritatívnou, neprerábať tú istú časť dvoma AI súčasne. Modulárny vývoj, malé hrateľné míľniky, overiť možnosti/licencie, reálne merania na MacBooku Air M4, žiadne platené generatívne API počas hrania.
- Nehodnotiť schopnosti modelu univerzálnymi neoverenými rebríčkami; uprednostniť efektívnu kontinuitu, testy a spätnú väzbu. 
