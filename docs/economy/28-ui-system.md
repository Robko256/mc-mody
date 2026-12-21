# Jednotný UI systém REALMS (všetky obrazovky)

## Dohodnuté
- 21.12.2026 Šimon: UI/UX obrazoviek je chaotické a s pribúdajúcimi údajmi bude horšie. Štýl pergamen/drevo sa páči.
- 21.12. schválený rámec v1 (`client/ui/FramedScreen`, `Ui`, `UiButton`): hlavička s účtom, záložky (1 záložka = 1 úloha), obsah, jedno hlavné tlačidlo so slovesom a sumou, správa o výsledku dole, inventár len kde treba.
- Žiadne výbery šípkami ◀ hodnota ▶. Voľby sú viditeľné naraz a priamo klikateľné (zoznam, mriežka).
- 21.12. 13:09 Šimon: chce **vlastný vizuálny jazyk REALMS**, nie vzhľad oficiálneho Minecraft GUI. Musí sa automaticky premietnuť do všetkých míľnikov (banka, firmy, NPC, trh, mena, nástenka, CB) a byť povinný pre budúce.

## Pravidlá (povinné pre každý míľnik)
1. Každá obrazovka Economy (a ďalších modulov) dedí zo spoločného rámca v `client/ui/`. Žiadna obrazovka si nekreslí vlastné pozadie, tlačidlá, farby ani písmo.
2. Vzhľad (farby, písmo, rámy, rozloženie) sa mení len v rámci. Zmena rámca sa tým prenesie na všetky obrazovky naraz.
3. Veľa údajov = zoznam + detail, filter, zoradenie, stránky; nie dlhé stĺpce v malom okne.
4. Texty sa nesmú skracovať ani pretekať: `Ui.fit` loguje `[review] skrátený text`, pred odovzdaním grep v logoch snímok SK aj EN.

## Návrh (čaká na Šimonov výber)
Tri smery na rovnakých 4 obrazovkách (register 26 firiem, výsledok firmy, 7 bánk, 13 tovarov):
https://claude.ai/artifact/Cpsd1qc7RYnormAAb5U2rB
- A Hlavná kniha (dvojstrana: zoznam vľavo, detail vpravo, záložky ako stužky) – odporúčané.
- B Kancelária (tmavý dashboard, bočné menu, tabuľky, grafy).
- C Pracovný stôl (kartotéka, papiere, tabuľa s cenníkom).
Spoločné pre všetky: celá obrazovka namiesto okna 320×200, jedno okno Economy so sekciami (blok len otvorí sekciu), vlastné písmo s licenciou OFL.
