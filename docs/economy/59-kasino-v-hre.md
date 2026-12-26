# Kasíno v hre (Chrám Fortúny)

Koncept `57-kasino-koncept.md` schválil zakladateľ 26. 12. 2026, 15:31. Tu je, čo je v kóde.

## Dohodnuté (zakladateľ)
- Všetko z časti Dohodnuté v 57. Navyše 26. 12., 16:17: veci v Economy sú priveľmi komplikované, kasíno sa má ovládať čo najjednoduchšie.

- 26. 12., 16:41: prvá podoba bola biedna; automaty majú byť ovocné a rôzne, Dare má v kasíne žiť, opíjať sa a hýbať sa, stačí jeho prítomnosť, aby chodilo viac ľudí. Animácie sú dôležité všade.

## Ako sa to hrá
- **Zakladateľ:** kláves B, Chrám Fortúny, Postaviť (40 000 €). Chrám sa postaví sám. Jeden klik doplní do kasy odporúčanú sumu a kasíno beží; na Prehľade sa dá prepnúť, či hostia vyhrávajú málo, bežne alebo veľa. Ostatné strany (Výhry, Sekcie, Podnikanie, Hostia, Dare) sú len pre toho, kto chce viac.
- **Hosť:** klikne na stôl alebo automat a hrá rovno z účtu. Žetóny sa zamenia samy a pri odchode sú zas na účte. Na recepciu chodí len ten, kto chce dať akcie alebo firmu, požičať si alebo kúpiť členstvo.
- **Percentá:** pod každým číslom je veta v eurách alebo v počte hier zo 100 a prirovnanie (`casino/Plain`).
- **Šťastie a smola:** stupeň mení návratnosť o 2 percentuálne body (`Odds.LUCK`), najviac 5 stupňov.
- **Dare:** zakladateľ ho raz stvorí a odvtedy trávi čas v kasíne, kým si ho nezavolá k sebe (klik naňho alebo strana Dare). Kým je v kasíne, chodí viac ľudí, stávky sú 8-krát vyššie a brána ALL IN je otvorená; prvé 3 dni je nával najväčší. Cez deň hádže mincou, večer pije, smeje sa a tancuje pri kolese, v noci je opitý a ráno spí na tróne.
- **Automaty:** štyri ovocné druhy s vlastnými obrázkami a výplatami: Čerešne (vyvážený), Citrusy (často a málo), Hrozno (zriedka a veľa), 777 (veľké výhry). Návratnosť majú rovnakú.

## Kód
- Pravidlá a peniaze bez Minecraftu: balík `economy/casino` (`CasinoBook` = všetky presuny peňazí, `Odds`, `Blackjack`, `Poker`, `CasinoState` = uložený stav).
- Svet: `world/CasinoService` (stoly, večer raz za deň, okno zakladateľa), `world/CasinoHouse` (stavba), `content/CasinoBlock` (kusy z viacerých častí).
- Hostia sú skutoční mešťania a magnáti, hrajú za peniaze svojich domácností; kto večer vyhrá, prehrá alebo príde o dom, si to pamätá (`Minds.happen`).
- Dare: `content/DareEntity` (telo), `world/DareService` (čo práve robí a kde je), `client/DareRenderer`; model a 14 pohybov `tools/art/kasino/dare.mjs`. Pravda je `CasinoState.dare`, telo sa neukladá.
- Ruch: `world/CasinoShow` (hostia ťahajú páky, krupiéri točia a rozdávajú, výherca skáče), gestá ľudí `content/Gesture` + `client/people/Gestures`; valce a kolesá kreslí `client/CasinoRenderer`. Je to len obraz, peniaze hostí počíta večer `CasinoBook`.
- Sada blokov `content/CasinoDecor` (tapety, mramor, rímsy, závesy, zábradlie) z `tools/art/kasino/steny.py`. Čierna, vínová, krémová, zlatá a fialová; nikdy zelená.
- Plán budovy `tools/art/podniky/kasino.py`, modely `tools/art/kasino`. Suterén patrí k budove (`VenueData.Site.whole`).
- Snímky `REVIEW_SCENE=kasino` (alebo `kasino_dom`, `kasino_okna`, video `kasino_pohyb`), GameTest `casino_house`, JUnit `CasinoTest`.

## Predpoklady (moje, dajú sa zmeniť)
- Cena 40 000 €, 8 platených ľudí, daň z hier mestu, bežné výplaty podľa 57.
- Hotové nastavenia výhier: `CasinoState.STYLES`.
- Bez modu Elite je zakladateľom majiteľ sveta alebo operátor.
- Kasíno je otvorené stále, hostia chodia hlavne od večera do rána.

## Chýba
- Hráč nemôže dať na recepcii dom ani pozemok, len akcie a firmu; mešťania domy dávajú.
- Liečba návyku na klinike, viac hráčov pri jednom pokrovom stole.
