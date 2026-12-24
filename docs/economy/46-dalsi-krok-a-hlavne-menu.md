# Ďalší krok a hlavné menu (24. 12. 2026)

## Dohodnuté (slová zakladateľa, 24. 12. 14:31)
- Mody sú chaotické; bez návodov zvonka nevie, čo robiť.
- Chce komplexné mody, ktoré sú ľahké na pochopenie: intuitívne, jednoduchšie, rýchlo naučiteľné, všetko funguje.

## Kde sa nový hráč stratil (z testovania a z prechodu cesty)
1. Nevie, čo má spraviť teraz. Kniha sprievodcu to vedela, ale bolo ju treba otvoriť a čítať.
2. Nevie, kde sa to robí: ktorý blok, kde stojí, či ho má vyrobiť.
3. Všetko naraz: burza, fondy, holding aj štát od prvej minúty.
4. Tri mody, tri spôsoby ovládania (zápisník, kronika, pečať).

## Návrh (moje predpoklady, dajú sa zmeniť)
- **Ďalší krok na obrazovke** (`world/GuideTrack`, `client/GuideHudLayer`): lístok vľavo hore s jedným krokom a jednou vetou, čo a kde. Keď krok splní, hra to oznámi a ukáže ďalší. Prepočet raz za 2 sekundy na hráča, posiela sa len zmena.
- **Kam ísť**: krok vie povedať miesto (`Guide.Step.at`); lístok ukáže smer a vzdialenosť, blok je vo svete označený aj cez steny. Dnes: pult predajne, radnica osady.
- **Urob to teraz**: krok vie otvoriť svoje okno odkiaľkoľvek (`Guide.Step.opens`): karta, register firiem, kronika osady.
- **Jedno menu na klávese B** (`HubScreen`): prvá strana „Čo ďalej“ s cestami a postupom, potom Moje firmy, Moje peniaze a „Osada a štát“ (iný mod sa pridá cez `HubService.add`). Kniha sprievodcu ostáva ako zoznam všetkých krokov.
- **Postupné odomykanie** (`Guide.Chapter.after`): Prvá firma po prvých eurách, Investície po založení firmy, Veľké podniky po dokončení Prvej firmy, Štát od 1 000 € na účte. Osada je otvorená hneď. Zámok je len v sprievodcovi a v menu, mechaniky hry nezamyká (kto vie, čo robí, môže hneď).
- Hráč si cestu môže zvoliť sám (Sledovať) a lístok vypnúť.

## Nerobené
- Miesto pre kroky, ktoré sa robia pri bloku bez pevnej polohy (trhový stánok, kurzová tabuľa): hra povie len čo vyrobiť alebo položiť.
- Ukážky v 3D (ako Ponder v Create), ľudské slová vo všetkých oknách, menej okien v Civilization a Governance.
