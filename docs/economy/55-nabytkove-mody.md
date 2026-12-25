# 55 – Nábytkové mody a zariadenie banky (25. 12. 2026)

**Zadanie zakladateľa (21:21):** pridať nábytkové a podobné mody, pozrieť, ako fungujú, a podľa toho zariaďovať budovy, začať bankou.

## Ako to funguje
- Mody nie sú povinné a nie sú v našich JAR-och: Paladin's má na modely a textúry licenciu Polyform Shield, Macaw's všetky práva vyhradené. Hráč si ich pridá vedľa nás.
- Keď v hre sú, stoličky a kreslá v budovách podnikov a v Centrálnej banke stoja z nich (`world/GuestFurniture`). Bez nich ostáva náš nábytok, budova je úplná v oboch prípadoch.
- Kreslo: Paladin's Furniture. Stolička: Macaw's Furniture, inak Paladin's.
- Budova postavená skôr sa prezariadi pri rannom otvorení podniku; Centrálna banka po načítaní sveta. Kus, ktorý hráč odstránil, sa nevráti.
- Keď hráč mod odoberie, Minecraft jeho bloky zmaže a miesta ostanú prázdne. Pomôže prestavba budovy.
- Sejfy, regály, schránky, stoly, prepážky a svietidlá ostávajú naše: majú funkciu v ekonomike (PIN, správa podniku, nočné zhasínanie), ktorú cudzí blok nemá.

## Čo sme sa z modov naučili
- Kus má jeden blok, hrany na celých bodoch textúry a jednoduchý obrys. Naša stolička siaha do druhého bloku a má zlomkové rozmery.
- Vec robí to, čím je: na stoličku sa sadá, skrinka sa otvára, vypínač ovláda lampy. Kus bez funkcie je len ozdoba a nemá stáť v ceste.
- Miesto sa zariaďuje podľa toho, kto ho používa. V Centrálnej banke si preto zákazník nemal kam sadnúť: pribudli kreslá vo výklenkoch sály, pri guvernérovom stole a stoličky k pultom na galérii.

## Pre vývoj
- `podniky/tvary.txt` (z `tools/art/podniky/nabytok.py`) hovorí, ktorý diel `biz_seat` je stolička alebo kreslo a kam sa pozerá. Čísla dielov sa nemenia.
- Ďalší mod alebo kus sa pridá v `GuestFurniture.WANTED` (mená blokov, berie sa prvý prítomný). Smer over snímkami `REVIEW_SCENE=sedenie` s modmi v `economy/run-review/mods` (priečinok nie je v Gite).
