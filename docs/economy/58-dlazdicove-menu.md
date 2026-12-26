# 58 Dlaždicové menu, peniaze na obrazovke a vlastný sprievodca (26. 12.)

## Dohodnuté so zakladateľom
- Záložky hore sú chaotické. Menu má byť z dlaždíc a na každú vec sa ide priamo.
- Peniaze sú viditeľné stále, aj počas hry.
- Sprievodca sa dá vypnúť, krok sa dá odškrtnúť ručne (keď ho hráč spravil inak, než hra pozná) a hráč si vyberie, čo chce robiť.
- Z troch návrhov platí spojenie A a B, základom je B.

## Ako to funguje
- **B** otvorí menu. Vľavo sú časti, stačí na ne ukázať myšou. Vpravo sú hneď stránky časti.
- **Questy**: krok, ktorý je na rade, výstrahy firiem a ostatné rozrobené cesty. **Sprievodca**: výber cieľa (Zarobiť, Rozbehnúť firmu, Postaviť mesto…), kroky so štvorčekom a vypínač.
- **Podniky**: hore firmy, pod nimi stránky vybranej firmy aj jej predajne, banky či novín. **Peniaze** a **Štát** sú karty so zoznamom stránok, lebo ich je veľa. **Osada**, **Elita** a **Kult** sú dlaždice.
- Pravý klik na dlaždicu ju pripne dole, najviac päť; šiesta vytlačí najstaršiu.
- Okno otvorené z dlaždice nemá záložky hore, má návrat „Menu“. Kto príde k bloku vo svete, má záložky ako doteraz.
- Hore na obrazovke je tenký pás: vľavo krok a smer k cieľu, vpravo peniaze a zmena za dnešok. **J** = mám hotovo, **H** = skryť krok. Peniaze ostanú.

## Pre ďalší mod
1. Klient: `HubPages.section(id, názov, ikona, Skin, poradie)` a `HubPages.window(kľúč, časť, ikona)` s `.tab(názov, ikona)` pre každú záložku okna v jej poradí, alebo `.page(...)` s vlastným otvorením. `.card()` = karta so zoznamom, `.portrait()` = postava hráča.
2. Server: `HubService.add(new Entry(kľúč, podmienka, otvorenie))`, živé číslo cez `HubService.notes` pod `kľúč#názov záložky`; hodnota „-“ dlaždicu skryje.
3. Obrazovka: `ready()` povie, kedy má dáta, aby sa dala prepnúť na vybranú stránku.

## Predpoklady (môžu sa zmeniť)
- Zamknutú cestu si hráč smie vybrať, zámok je len odporúčanie.
- Ručné odškrtnutie platí len pre sprievodcu, hra zaň nič nedáva.
- Dnešná zmena peňazí je rozdiel oproti začiatku herného dňa.
