# Svedkovia a reakcie ľudí

26. 12. 2026. Prvý míľnik konceptu „živí ľudia“ (https://claude.ai/artifact/1kjKLcX783FGYs24JgfhYK).

## Dohodnuté
- Zakladateľ 26. 12.: „poďme postupne. To, čo najlepšie osvieži hru, ako prvé.“
- Ďalšie míľniky (denný život a klebety, návraty, prepojenie s modmi) nasledujú až po ňom.

## Ako to funguje
- **Reakcie na ulici** (obyvatelia osady aj návštevníci podnikov): kto hráčovi dôveruje, zakýva; kto sa bojí, cúvne; kto sa hnevá, pohrozí päsťou. Bojazlivý sa zľakne aj zbrane v ruke. Jeden človek reaguje najviac raz za minútu.
- **Krádež**: podrep, prázdna ruka, klik na človeka. Nad lištou je vopred vidieť, na koľko percent si to všimne.
- **Bitka**: úder do človeka. Zranenie nevznikne, vznikne zločin.
- **Svedok** podľa toho, čo naozaj videl: červené oko = tvár, zlaté oko = len kabát, ucho = len niečo počul. Tvár zakryje čokoľvek na hlave.
- Svedok beží asi 30 sekúnd za strážou. Klik naňho otvorí kartu: ospravedlniť sa a zaplatiť, podplatiť, zastrašiť. Poctivý úplatok odmietne, odvážny sa nezľakne.
- **Plagát** pri radnici ukazuje len to, čo svedkovia videli: tvár, alebo tmavý obrys s kabátom.
- **Stráž** spozná tvár alebo kabát, dobehne hráča a vypýta si pokutu. Prezlečenie pomáha. Útek pokutu zvýši o 25 %, najviac na trojnásobok. Po 7 herných dňoch sa na zločin zabudne.

## Predpoklady (návrh, dajú sa zmeniť)
- Zákon platí aj pre vlastníka osady. Pokuta ide do pokladnice osady.
- Pokuta = ukradnuté + 2 denné mzdy (krádež) alebo 4 (bitka).
- Svedkom je len obyvateľ tej istej osady.
- „V obchode ťa neobslúžia“ z konceptu v tomto míľniku nie je.
- Žiadna hierarchia nepriateľov: svedectvo mení len názor ľudí a to, či stráž hráča spozná (US 10,926,179; vlastný výklad, nie právne posúdenie).

## Kód
- Economy: `mind/Reactions` (čo človek spraví), `content/Gesture` + `client/people/Gestures` (pózy), `client/people/Marks` (značky nad hlavou), `menu/PersonMenu.Pleas` (iný mod ponúkne na karte človeka možnosti).
- Civilization: `core/Law` (pravidlá bez sveta), `world/LawData` (uložené prípady), `world/LawService` (priebeh), `content/WantedPosterBlock`, ciele tela v `world/CitizenEntity`.
- Kresby `tools/art/civ/znacky.py`. Snímky `REVIEW_SCENE=svedkovia`, testy `LawTest`, `civ_law_*`.
