# Míľnik G7 – politická mapa, provincie, armáda a vojna
24. 12. 2026. Nadväzuje na [09](09-milnik-g6-krizy-a-moc.md). Čísla sú návrh na testovanie.

## Čo sa dá v hre
1. **Mapa** – siedme okno štátu (poľný stan): Mapa, Provincie, Vojsko, Vojna. Otvorí ho nový blok **Mapový stôl** alebo tlačidlo v ostatných oknách.
2. **Územie** tvoria sektory 64 × 64 blokov. Štát dostane zem okolo štátneho stola, Prístavné a Horné mesto ležia vedľa prvého štátu. Voľný sektor pri vlastnej hranici sa dá zabrať raz za 3 dni; cena s každým záberom rastie.
3. **Štyri pohľady na mapu:** krajiny, provincie, vojsko, vzťahy. Povrch (hory, les, voda, močiar…) vychádza zo skutočného sveta a pomáha obrancovi.
4. **Provincie:** hráč ich pomenuje a skladá zo sektorov. Majú správcu, vernosť s dôvodmi a tri formy správy: riadi vláda, samospráva (10 % daní ostane doma), autonómia (25 %). Provincia s vernosťou pod 25 % sa po 14 dňoch odtrhne.
5. **Vojsko:** domobrana, pechota, jazda a obliehacie stroje. Počet mužov obmedzuje zákon o vojenskej službe (3, 8 alebo 15 % obyvateľov). Štát platí výzbroj a denný žold; nezaplatení vojaci odchádzajú.
6. **Rozkaz** sa dáva klikom na mapu. Oddiely sa hýbu raz za herný deň, bitky rozhoduje sila, výcvik, morálka, povrch a náhoda.
7. **Vojna** sa vyhlasuje o územie, o náhradu alebo za krivdy; rozhodne o nej ten, komu to dáva ústava. Pakt a prímerie ju zakazujú, spojenci napadnutého sa pridajú.
8. **Mier:** návrat k starým hraniciam, ponechanie obsadenej zeme, náhrada v peniazoch alebo kapitulácia. Šancu na súhlas vidno vopred. Územie sa zmení až mierom; po ňom platí prímerie.
9. **Cudzie krajiny** samy verbujú, bránia sa a pri zlých vzťahoch pohrozia vojnou niekoľko dní vopred.
10. **Následky:** únava z vojny kazí náladu, obsadená zem znižuje výrobu mesta a dobytá provincia kladie odpor.

11. **Vojaci vo svete:** pri oddiele, ktorý je blízko hráča, stoja postavy vo farbe krajiny (domobrana, pechota, jazda na koňoch, katapult s obsluhou). Nepriateľské oddiely v susedných sektoroch sa postavia na hranicu a bijú sa. Nepriateľ zaútočí aj na občana štátu, s ktorým je vo vojne.

## Predpoklady (návrh)
- Štyri sektory okolo hlavného mesta sú srdce krajiny a mierom sa nedajú odobrať, takže hráč o štát vojnou nepríde.
- Vojna je na mape, nie v teréne: o území rozhoduje denný výpočet, bitky neničia stavby hráčov a pri vypnutej hre sa nič nedeje.
- Jedna postava zastupuje troch mužov, oddiel ich má najviac 12 a spolu 40 (nastavenie `soldiers`, 0 = vypnuté). Padlá postava uberie oddielu jedného muža a v ten deň sa nenahradí.
- Zabitie cudzieho vojaka bez vojny zhorší vzťah krajín o 5 %. Vojaci nič nepustia a neukladajú sa.
- Silu cudzieho vojska vidí štát len u spojencov, nepriateľov a po vyzvedaní. Vojsko vlastného štátu nevidí hráč, ktorý nie je občanom.
- Výzbroj vyrobia remeselné firmy mesta, preto peniaze ostanú v obehu.
- Dobytá zem platí týždennú rentu z peňazí krajiny, ktorej patrila.

## Meranie
Nečinný mierový štát: 112 dní bez vojny. Útok na Prístavné: 7 dní do mieru so ziskom územia, dobytá provincia má vernosť 28 %. Štát bez vojska prehrá s Horným mestom za 15 dní a ostanú mu 4 sektory; so 40 pešiakmi 90 dní bez bitky.

## Čo ešte nič nerobí
Opevnenia a obliehanie skutočných stavieb, námorná vojna (Maritime).

## Technika
`core/Atlas` (sektory, záber, provincie), `Warfare` (vojsko, bitky, mier, správanie krajín) a dáta `Sector`, `Province`, `Corps`, `War`, `Terrain`; `world/StateMap` číta povrch z generátora biómov bez načítania chunkov; okno `client/AtlasScreen`, vzhľad `Skin.WAR`. V Economy šesť správ `state_*`. Vojaci: `world/Garrison`, `SoldierEntity`, `client/SoldierModel`, textúry `tools/art/gov_soldiers.py`. Testy `WarfareTest`, GameTesty `gov_map_war`, `gov_map_cheats`, `gov_soldiers`.
