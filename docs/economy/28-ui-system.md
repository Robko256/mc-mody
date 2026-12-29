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
5. **Žiadne zlomky, všade percentá** (Šimon 22.12.): „40 %“, nie „2 z 5“, „tretina“ ani „polovica“. Skutočné množstvá (kusy, dni, strany zoznamu) ostávajú číslom.
- (zrušené 25. 12.) 21.12. 13:20 Šimon zvolil smer **A Hlavná kniha** (z 3 smerov, https://claude.ai/artifact/Cpsd1qc7RYnormAAb5U2rB): stále pocit MC, ale „nie všade kocky“, moderný stredovek. 13:24 zvolil písmo **Kniha 3 · kupecká**: nadpisy Texturina, text Vollkorn, štítky Tiny5 (všetky OFL, licencie v `economy/licenses/`). Čísla a sumy vždy Vollkorn (pixelové písma nemajú istý €).
- 13:29 Šimon: „urob to tak, ako si navrhol“ → Kniha na všetkých obrazovkách Economy (bankomat, prepážka, terminál, register firiem, pokladňa CB, trhovisko, nástenka, Ekonomika mesta).

## Čistá tma (platí od 25. 12. 2026)
**Dohodnuté:** 25. 12. si Šimon z návrhov vybral smer **B Čistá tma** a dodal, že v knihe už nemusí byť nič, rozhoduje prehľadnosť a funkčnosť. Platí pre všetky okná vo všetkých modoch. Staré smery (Kniha, rámy podľa miesta, sieň Elity, krypta, medzipriestor) sú zrušené.

- Okno nemá rám ani papier. Svet za ním je stmavený (`Skin.frame`: okraje `EDGE`, stred `MIDDLE`; okno s veľkou postavou prepíše `middle()`).
- Miesto odlišuje **jedna farba** (`Skin.accent`): podčiarknutá záložka, čiarka pri vybranom riadku, vybraná možnosť. Nové miesto = nový riadok v `Skin`, nič viac.
- **Jedno biele tlačidlo na okno** (`PRIMARY`) = hlavná akcia. Ostatné `SECONDARY` (priesvitné), zvolená možnosť z viacerých `CHOSEN` (podčiarknutá), nevratné `DANGER` (červené).
- Vybraný riadok zoznamu: `Ui.selected`. Pole na písanie sa oblieka samo, nápoveda v ňom cez `Ui.hint`.
- Farby textu len z `Ui` (`INK`, `INK_SOFT`, `INK_DISABLED`, `STAMP` zlatá, `GREEN`, `RED`). Na svetlých obrázkoch (mapa, vlajka) obrys `Ui.OUTLINE`. Tmavé odtiene na texte nepoužívať, na tme ich nevidno.
- Obrázok len vtedy, keď niečo hovorí (postava, stavba, mapa, hmyz). Žiadne ozdoby okolo.
- Rozmer 400×240 bodov GUI (`Ui.W/H`), ľavý stĺpec `LX0..LX1`, pravý `RX0..RX1` (176 bodov), najviac 6 záložiek (okno s krátkymi názvami cez `maxTabs()` 7, dnes len cirkev). Podnadpis, nadpis, obsah od `Ui.TOP`, vpravo od `Ui.RTOP`, správa o výsledku vpravo dole (`status()`).
- Písmo **Inter** (Medium a SemiBold, OFL, `economy/licenses/OFL-Inter.txt`), `Ui.BODY/BOLD/BIG/TITLE/LABEL`.
- **Výnimka: čítanie novín je skutočný papier** (Šimon 25. 12. 09:04: „noviny by mohli už vyzerať fakt jak noviny“). `PaperScreen` vracia `print()` = `Ui.Print.PAPER`, tajná strana Elity `NIGHT` (čierny papier). Rámec nakreslí list, `Ui` sám prepne písmo na Source Serif 4 a farby okna na atrament (`Ui.tone`), takže aj cudzí mod kreslí na papier obyčajnými funkciami `Ui`. Priame `g.fill` na papieri vždy cez `Ui.tone`. Redakcia a ostatné okná ostávajú v Čistej tme.

## Rámec a história
- Obrazovka s kontajnerom dedí `FramedScreen`; obrazovka bez kontajnera (Ekonomika mesta) kreslí `Skin.frame` a používa tie isté `UiButton` a `Ui` pomocné metódy.
- (zrušené 25. 12., teraz Inter) 21.12. 15:41 Šimon: písmo Kniha 3 je v hre „hrozné“, treba čitateľnejšie. Zmena: text, sumy a nadpisy **Source Serif 4** (Medium/Bold, bežné číslice; Vollkorn mal staré číslice „1 211“ ako „I 2II“), štítky písmom Minecraftu (ostré pixely). Texturina, Vollkorn a Tiny5 odstránené.
- (zrušené 25. 12.) 21.12. 16:14 Šimon: písmo „už je lepšie“, ale banka, terminál a nástenka nemôžu všetky vyzerať ako kniha, „všetko sa musí líšiť“. Zmena: `client/ui/Skin` – každé miesto má vlastný rám, obrys mimo okna a tvar záložiek, rozloženie a obsah ostávajú spoločné:
  - kniha = register firiem; banka (prepážka, pokladňa CB) = kamenné stĺpy, mramorový pult, mosadzná mriežka; bankomat = oceľová skriňa so štítom a výdajom; terminál = tmavé zariadenie s farebnými tlačidlami a bločkom; nástenka = dubový rám, korok, pripnuté listy, lístky ako záložky; trhovisko = stĺpiky a pruhovaná markíza, vlajky ako záložky; Ekonomika mesta = úradná listina s modrým rámom a pečaťou.
  - Nová obrazovka si vyberie existujúci `Skin` (alebo sa pridá nový v `Skin.java`); vlastné kreslenie rámu v obrazovke je zakázané.
- **Mapa a celá obrazovka** (22. 12.): `client/ui/TownMap` je spoločná mapa (ťahanie, približovanie, zhluky, filter), `client/ui/HousePicture` náčrt stavby z jej blokov. Obrazovka, ktorá potrebuje celé okno, prepíše `FramedScreen.fullPage()`.

## Úzke obrazovky (25. 12.)
- Minecraft pri automatickej mierke nechá na šírku aj len 320 bodov; 16 : 10 pri 1920 × 1200 dá 384 a okno má 400. `FramedScreen` preto na čas otvorenia zníži mierku tak, aby sa okno zmestilo celé, a po zatvorení ju vráti.
- Lístok v pravom dolnom rohu obrazovky si berie spodný okraj z `Ui.corner(g, w)`: keď by prekryl výbavu, životy alebo jedlo, stojí nad nimi (týka sa to aj mierky 427 bodov, teda bežného MacBooku).
- Kontrola okien členov Elity po slovensky aj anglicky: `REVIEW_SCENE=okna_clenov`.
- Každé nové alebo zmenené okno skontroluj aj na úzkej obrazovke a po anglicky: `REVIEW_SIZE=1152x720 REVIEW_SCENE=<scéna> tools/review/capture.sh <modul> en_us`, potom v logu hľadaj „skrátený text“. Orezaný text sa skracuje v preklade, nie menším písmom.
- Vybraná karta: rám farbou miesta, výplň `PAPER_HI`. `ROW_SELECTED` je priesvitný, na farebnej ploche by bol text nečitateľný.
