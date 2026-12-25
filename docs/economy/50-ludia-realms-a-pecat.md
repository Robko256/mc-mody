# 50 – Ľudia REALMS a pečať (25. 12. 2026)

Zadanie zakladateľa: pestré obyvateľstvo, „nie len skiny ako hráči“, prerobiť mobov, pečať má fungovať podstatne lepšie.
Podklady: Minecraft Comes Alive / Villagers Reborn (ľudské postavy, rodiny), Diversify (pestrosť), Guard Villagers
(https://modrinth.com/mod/villagers-reborn, https://modrinth.com/mod/diversify). Vlastné modely a textúry, nič prevzaté.

## Dohodnuté (zadanie)
- Obyvatelia nemajú vyzerať ako hráči v inom skine.
- Pečať má byť jasnejšia a rýchlejšia na použitie.

## Urobené (návrh Claude, zakladateľ uvidí na obrázkoch)
- **Jeden človek pre všetky mody.** Model a vrstvy ľudí sú v Economy: `people/Look`, `people/Person`, `client/people`
  (`PersonModel`, `PersonLooks`, `Outfit`, `PersonRenderer`), textúry `textures/entity/person/`. Civilization len priradí odev práci (`CitizenLooks`).
- **Postava sa odvodzuje zo vzhľadu** (nič nové sa neukladá): štyri postavy (štíhla, bežná, plecnatá, tučná), výška 86 až 109 %,
  starec je zhrbený a má palicu, staršie ženy častejšie šatku, časť mužov čapicu alebo klobúk, každý siedmy plášť, každý štvrtý mešec.
- **Odev práce v 3D:** plášť (strážnik, správca, kňaz, učenec, obchodník), batoh (kuriér, baník, lesník, bylinkár, rybár), mešec.
  Čapice povolaní, ktoré boli nakreslené, ale model ich neukazoval (strážnik, kováč, baník a ďalšie), sa už kreslia.
- **Ľudia v budovách Economy** (úradníci centrálnej banky a podnikov, predavači, stavbári poisťovne, návštevníci, figúrky pri pulte a stánku)
  sú ľudia REALMS, nie dedinčania: nový typ `realms_economy:staff` (`StaffPerson`), `VenueVisitor` má rovnaký vzhľad. Odev podľa povolania dedinčana.
  Starí dedinčania v centrálnej banke sa vymenia sami; v už postavených budovách podnikov ostanú do prestavby.
- **Pečať, Čísla:** prvá skupina **Moje** (účet hráča, jeho firmy, banka, fondy), nové číslo „Peniaze na účte hráča“ (`purse|uuid`, skupina Ľudia),
  **hľadanie** naprieč skupinami bez ohľadu na dĺžne, tlačidlá −50 %, −10 %, +10 %, 2× namiesto počítania z hlavy, štyri riadky zoznamu.

## Neurobené
- Vojaci štátu (majú vlastný model s koňom a strojom) ostali bez zmeny.
- Druhy bytostí (trpaslíci a pod.) čakajú na mod World; `Species` na ne má háčik.

## Siluety (25. 12., druhá časť)
- `PersonModel` má nové diely: zvonová sukňa v dvoch stupňoch (`flare`, `hem`), tunika cez nohavice (`tunic`) a nadýchané rukávy (`puff`). Strih sa odvodzuje zo vzhľadu (`Look.roll` 8 až 10), neukladá sa.
- Diely berú farbu z existujúcich miest textúry (sukňa, trup, ruky), textúry sa nemenili.
- Stále platí: telo stojí na mriežke hráča. Úplne vlastná stavba tela (iné proporcie, GeckoLib) je samostatná práca.
