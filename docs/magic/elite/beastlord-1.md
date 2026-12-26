# Vládca svorky v hre – 1. časť: svorka, Alfa a osem mocí

> **Novšie (26. 12.)**: klávesy, čakania a účinok na obyčajné tvory platia podľa `docs/elite/15-clenovia.md`; „raz za deň“ a „len ľudia“ v tomto zápise už neplatia.
25. 12. 2026. Koncept: [beastlord.md](beastlord.md) (zakladateľ ho schválil 25. 12. vrátane jednoduchého štýlu postavy). Kód: `elite/`, balík `sk.realms.elite.beast`.

## Dohodnuté
- Vernosť je prirodzená, bez krotenia, kŕmenia a náhody. Divoká zver mu nikdy neublíži.
- Bežne vyzerá ako Lovec, po premene ako Alfa. Farba je oranžová, žiadna zelená.
- Jednoduchý štýl postavy patrí len jemu, ostatní členovia ostávajú prepracovaní.

## Ako sa hrá
1. Určí ho operátor `/elita vladca <hráč>`, alebo sa naň zakladateľ prepne v okne Členovia Elity (kláves N).
2. Krátke R použije vybranú moc, podržané R otvorí koleso; v jeho strede je okno Svorka (svorka, aspekty, moci, divočina, ovládanie).
3. Na koho udrie, na toho ide aj svorka. Na Perorožcovi a Balvancovi sa jazdí (klik prázdnou rukou).
4. Smrť zvieraťa je naozajstná. Pod 25 % zdravia uteká k pánovi, doma sa vylieči.

## Moci (čísla sú môj návrh, meniteľné v `Beastlord.Power`)
| Moc | Čakanie | Trvanie | Účinok |
|---|---|---|---|
| Alfa | 10 s | kým sa nezmení späť | väčší a silnejší, zver do 24 blokov skloní hlavu |
| Puto | – | – | divoké zviera do 12 blokov sa pridá; so zakrádaním odíde domov |
| Rozkaz | – | – | cieľ do 40 blokov, bez cieľa prepne So mnou, Stráž, Voľno |
| Oči svorky | 90 s | 60 s | pohľad a pohyb v tele zvieraťa, vidno všetko živé |
| Stopa | 2 min | 60 s | stopy za posledný herný deň |
| Aspekt | 5 min | 3 min | Krídla, Skala, Hlbina alebo Pahreba, každý so slabinou; treba zviera, ktoré ho požičia |
| Hranica divočiny | 30 s | herný deň | okruh 32 blokov, kto v ňom rúbe alebo loví, toho zver vyženie; nie pri meste |
| Brána z parohov | 30 s | 8 s | privedie zvieratá z domu, so zakrádaním ich odvedie |

## Svorka
- Vonku naraz 24 bodov, spolu najviac 16 členov.
- Vlastné tvory: Šepotka 1 (lesy), Pahrebník 2 (savana, pustatina), Perorožec 4 (hory), Balvanec 5 (tajga). Body bežnej zveri sú v `Kin`.
- Nepridajú sa ľudia, príšery okrem pavúkov, skrotené a pomenované zvieratá. Na ľudí v osadách ani na zakladateľa svorka sama nezaútočí.

## Poistky
- Pravdu má záznam `Beastlord.Friend` v `BeastSavedData`, bytosť vo svete je len telo. Zviera doma neexistuje vo svete, nedá sa zdvojiť.
- Stopy a pohľad očami žijú len v pamäti. Chunky sa nenačítavajú násilne. Obrys živých a stopy posiela server len Vládcovi.

## Modely a snímky
`tools/art/elite/vox/beast.mjs` (12 modelov), ikony `beast_icons.sh`, kresby `tools/art/elite/beast.py`, okno `Skin.PACK`. Snímky `REVIEW_SCENE=svorka`. Len testy Vládcu: `./gradlew :elite:runGameTestServer -PgameTests=realms_elite:beast_*`.

## Ešte nie je
Sídlo na chrbte živého ostrova, chov, prastará svorka (Hlbinec, Horochod, Pralesník), Volanie, podniky a členstvo cez ne.
