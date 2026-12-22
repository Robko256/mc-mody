# 31 – Fáza 2, míľnik 2: návrhy (poisťovňa, holding, register, obchod medzi mestami)

**Stav 22. 12. 2026: NÁVRH, čaká na schválenie zakladateľa. Žiadna herná logika nie je naprogramovaná.** Dohodnuté rozhodnutia sú v [30](30-faza-2.md); tu je len to, čo navrhlo vlákno. Čísla na obrazovkách sú ukážkové.

## Podoba vo svete
- **Poisťovňa:** značka na poistenom dome; pri škode červená páska, lešenie a stavbári; obhliadka zápisníkom zvýrazní riziká na blokoch; hlavný blok je mapový stôl.
- **Holding:** zlatý strom (vetva = dcéra, listy = ako sa jej darí), najatý manažér pri ňom, trezor za portrétom na presuny.
- **Register:** kartotéka CB; upomienka je list na dverách (1–3 pečate) a kópia v inventári.
- **Obchod:** stanica s vozom, tabuľou príchodov a smerovníkom.

## Otázky na zakladateľa (s odporúčaním)
1. Úvery hráčom so zástavou pridať do tohto míľnika (inak nemá register pre hráča zmysel) – áno.
2. Licencia poisťovne: imanie 150 000 €, licencia 15 000 € namiesto 500 000 / 50 000 €.
3. Tunelovanie je riskantné len pri dcére s inými vlastníkmi alebo veriteľmi; trest = vrátiť sumu + 50 %.
4. Cudzie mestá len ako dáta a mapa, vo svete až s modom World.

## Navrhnuté pravidlá
- Bloky zničené v poistenej zóne nevypadnú (inak oprava duplikuje bloky). Oprava vráti stav z poslednej obhliadky; nová obhliadka po prestavbe zadarmo. Tovar sa platí trhovou cenou.
- NPC klienti poisťovne sú len záznamy a vlajky na mapovom stole.
- Holding: a.s. 25 000 €, bez licencie. Plat manažéra podľa úrovne 1–5: 300 / 560 / 1 050 / 1 750 / 2 800 € za **týždeň**.
- Register: známka A–E, 28 dní bez meškania = o stupeň lepšia, zápis zmizne 56 dní po splatení. Upomienky po 1., 3. a 7. dni, po 14 dňoch zástava. Typ firmy „úverový register“ sa zruší (vedie ho CB). List na dverách prezradí, že niekto dlhuje, nie sumu.
- Obchod: Prístavné (3 dni) a Horné mesto (4 dni), pracovné mená; doprava 4 %, platba cez banku 1 %; veľká dodávka zrazí cenu v cieli.

## Ukážka
`python3 tools/art/concept_m2.py .` (modely a scény) a `REVIEW_SCENE=navrhy tools/review/capture.sh economy sk_sk`. Obrazovky kreslí `client/review/ConceptScreen` (len snímky), vzhľady sú v `Skin` (INSURANCE, HOLDING, REGISTER, TRADE).
