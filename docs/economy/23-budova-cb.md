# Economy – budova Centrálnej banky zo základného kameňa (návrh na schválenie)

## Dohodnuté (zakladateľ 21.12.2026)
- CB nie je jeden blok v meste, ale reprezentačná inštitúcia „ako každá CB“ s bankomatmi.
- Postaví sa zo **základného kameňa**: hráč položí kameň, dodá materiál a postaví sa budova (stĺpy, sála, prepážky, trezor, bankomaty).

## Dohodnuté (zakladateľ 21.12.2026, 2. správa)
- **CB sa postaví automaticky**, hráči pre ňu nestavajú ani nezháňajú suroviny (je to centrálna inštitúcia sveta). Mechanika základného kameňa nižšie je tým **zrušená**.
- Nemusí byť obrovská; dôležité sú **detaily a duša**, aj v interiéri. Na to môžu vzniknúť vlastné dekoračné bloky.
- Prvý návrh vzhľadu (klasicistický chrám nižšie) zakladateľ zamietol („príšerné“). Referencie poslal 21.12.: biela klasicistická banka so stĺpmi a štítom, fantasy banka s vežami, hodinami a zástavami, dvojpodlažné biele priečelie s vysokými oknami, podzemná sála s lustrom, stredoveká kamenná banka s kupolou (súbory v projekte `economy/cb-referencie/`).

## Návrh Claude – vzhľad, verzia 3 (22.12.2026, čaká na schválenie)
Náhľad so snímkami z hry: projektový priečinok `economy/centralna-banka/nahlad`. Hernú implementáciu nerobíme, kým zakladateľ vzhľad neschváli.

**Čo je z ktorej referencie**
- Biela klasicistická banka: portikus so 6 stĺpmi, modré pole štítu s bielym reliéfom, viacvrstvová rímsa, schodisko.
- Fantasy banka: hodinová veža, dve nárožné veže s prehnutými šindľovými strechami, drevený lem striech, zástavy vo vetre, veľký nápis.
- Dvojpodlažné priečelie: balkón za stĺpmi, vysoké okná v drevených rámoch, visiace lampáše, záhony po stranách schodov.
- Podzemná sála: otvor v podlahe s výhľadom do trezoru, veľký luster, kazetový strop.
- Stredoveká banka: zoskupené kamenné piliere veží, vikiere, hrázdenie, komíny.

**Rozmer:** 31 × 33 blokov aj so schodiskom, špička hodinovej veže asi 56 blokov, trezor 4 bloky pod terénom. Je väčšia než verzia 2 (21 × 19), lebo detail potrebuje miesto.

**Vnútri:** sála s galériou dookola, 4 rady prepážok s mosadznými mrežami, trezorové dvere v osi vstupu, trezor so schránkami a zlatom, pracovňa guvernéra na galérii, točité schody v nárožných vežiach, 4 bankomaty pri vchode.

**Ako to vzniklo:** `tools/art/cb/` (`kit.py` stavebnica, `parts.py` prvky, `building.py` budova). Hmota je z vanilla blokov, tvarované prvky z malých kvádrov v mriežke 16 px na blok. V náhľade tvarované prvky nesie prototypový resource pack na nepoužitých múrikoch, v JAR-e nič nie je. Snímky: `REVIEW_SIZE=1920x1080 REVIEW_SCENE=cb tools/review/capture.sh economy sk_sk`; rýchle ladenie `REVIEW_SCENE=cbloop`.

**Po schválení (ešte neurobené):** vlastné bloky modu z tvarovaných prvkov, automatické postavenie vo svete a výber miesta, ochrana proti rozbitiu, funkčné prepážky a bankomaty, idúce hodiny, schody do trezoru za trezorovými dverami, meranie FPS na MacBooku.

## Stav (21.12.2026)
- Verziu 2 zakladateľ zamietol („vyzerá hrozne“, z referencií sa nič neprevzalo) a vzhľad CB **odložil**. Pokladňa CB zostáva zatiaľ samostatným blokom.
- Poučenie pre ďalší pokus: referencie stoja na hĺbke fasády (viac vrstiev, schody a dosky ako rímsy a rámy, vystupujúce piliere, presahy striech). Rovné steny z generátora to nedosiahnu; buď stavať s hĺbkou po prvkoch, alebo použiť licencovanú schematiku od staviteľa.

## Návrh Claude – vzhľad, verzia 2 (zamietnutá)
- Stredoveká banka podľa referencií: kamenné prízemie (machové a popraskané tehly), hrázdené poschodie, strmá bridlicová strecha s vikiermi a komínom, vstupná veža s hodinami (skutočné hodiny v rámoch) a ihlanom so zástavou, dve nárožné vežičky so zástavami, portál s trojkrídlovými dverami, lampy, kvetináče, bankomaty pri vchode.
- Interiér: dvojpodlažná sála s galériou, luster so sviečkami a lampášmi, trámy, prepážky CB za mrežami, trezor s kovovým kolesom, zlato a smaragdy, knižnice, lavice, rastliny, koberec.
- Rozmer ~21 × 19, veža ~33 blokov. Generátor `tools/art/cb_building.py` (v1 aj v2 sú v histórii gitu).
- Ďalší krok po schválení smeru: vlastné dekoračné bloky (ciferník, trezorové dvere, mince a vrecia, váhy, pečiatky, luster).

## Návrh Claude – vzhľad (zamietnutá prvá verzia) (prvá verzia, `tools/art/cb_building.py`)
- Klasicistický chrám peňazí: 25 × 23 blokov, výška 20 vrátane kupoly. Kamenný sokel so schodiskom cez celé priečelie, portikus so 6 kremennými stĺpmi, trojuholníkový štít so zlatým znakom, bridlicová strecha (rovnaká ako strieška bankomatu), medená kupola s lucernou nad halou.
- Vnútri: sála so šachovnicovou podlahou a červeným kobercom, 4 prepážky CB za mrežami (výkup), trezor so železnými dverami v osi vstupu, lustre na reťaziach, lavice. Bankomaty Mestskej banky: 2 v portiku pri vstupe, 2 v sále.
- Snímky z hry: `REVIEW_SCENE=cb tools/review/capture.sh economy sk_sk`.

## Návrh Claude – mechanika
1. **Základný kameň CB** (predmet a blok): recept v survival (4 tesané kamenné tehly, 4 zlaté ingoty, kniha). Na svet len jedna budova CB; druhý kameň sa nepoloží.
2. **Položenie:** pred položením sa ukáže obrys plochy. Plocha musí byť voľná (tráva, kvety, sneh, lístie a prírodný terén sa odstráni, hráčske stavby nie: kameň ukáže, čo prekáža). Mierny svah vyrovná sokel.
3. **Stavenisko:** klik na kameň otvorí zoznam materiálu a postup. Materiál sa dodáva po **4 etapách**: základy a podlaha → steny a stĺpy → strecha, štít a kupola → interiér. Po dodaní etapy sa časť postaví po vrstvách (lešenie, zvuk, pár sekúnd na vrstvu), len keď je hráč nablízku (žiadne vynútene načítané chunky). Rozbitie kameňa pred dokončením vráti dodaný materiál.
4. **Materiál podľa skupín** (hráč nemusí zháňať presný blok): kamenné tehly ~580, svetlý kameň ~860 (kalcit, diorit alebo kremeň), tmavá bridlica ~700 (deepslate), andezit ~310, kremeň 51 blokov, sklo ~45, meď 41 blokov, železo ~20 blokov, zlato 3 bloky, trochu dreva a vlny. Spolu ~2 900 blokov. Násobok materiálu v configu (napr. 0,5 pre ľahší server).
5. **Po dokončení:** prepážky CB (výkup) a bankomaty sú súčasťou budovy. Budova je chránená pred rozbitím a výbuchmi. Samostatná pokladňa CB sa už nebude vyrábať; existujúce kusy fungujú ďalej. Neskôr sa na budovu naviažu sadzba CB, nástenka a dohľad nad bankami.

## Otvorené otázky
- Má hráč za stavbu dostať odmenu (napr. zákazku od CB z pokladnice sveta), alebo je odmenou samotná inštitúcia?
- Kupola áno/nie, farba strechy, veľkosť (dá sa zmenšiť na ~19 × 17 pre lacnejšiu verziu).
