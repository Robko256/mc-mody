# Kasíno v hre (Chrám Fortúny)

Koncept `57-kasino-koncept.md` schválil zakladateľ 26. 12. 2026, 15:31. Tu je, čo je v kóde.

## Dohodnuté (zakladateľ)
- Všetko z časti Dohodnuté v 57. Navyše 26. 12., 16:17: veci v Economy sú priveľmi komplikované, kasíno sa má ovládať čo najjednoduchšie.

## Ako sa to hrá
- **Zakladateľ:** kláves B, Chrám Fortúny, Postaviť (40 000 €). Chrám sa postaví sám. Jeden klik doplní do kasy odporúčanú sumu a kasíno beží; na Prehľade sa dá prepnúť, či hostia vyhrávajú málo, bežne alebo veľa. Ostatné strany (Výhry, Sekcie, Podnikanie, Hostia, Dare) sú len pre toho, kto chce viac.
- **Hosť:** klikne na stôl alebo automat a hrá rovno z účtu. Žetóny sa zamenia samy a pri odchode sú zas na účte. Na recepciu chodí len ten, kto chce dať akcie alebo firmu, požičať si alebo kúpiť členstvo.
- **Percentá:** pod každým číslom je veta v eurách alebo v počte hier zo 100 a prirovnanie (`casino/Plain`).
- **Šťastie a smola:** stupeň mení návratnosť o 2 percentuálne body (`Odds.LUCK`), najviac 5 stupňov.
- **Dare:** zakladateľ ho pozve na 3 dni, alebo ho privolá iný mod cez `api/CasinoApi`. Brána sa otvorí, stávky sú 8-krát vyššie, väčšina hostí ide do ALL IN.

## Kód
- Pravidlá a peniaze bez Minecraftu: balík `economy/casino` (`CasinoBook` = všetky presuny peňazí, `Odds`, `Blackjack`, `Poker`, `CasinoState` = uložený stav).
- Svet: `world/CasinoService` (stoly, večer raz za deň, okno zakladateľa), `world/CasinoHouse` (stavba), `content/CasinoBlock` (kusy z viacerých častí).
- Hostia sú skutoční mešťania a magnáti, hrajú za peniaze svojich domácností; kto večer vyhrá, prehrá alebo príde o dom, si to pamätá (`Minds.happen`).
- Plán budovy `tools/art/podniky/kasino.py`, modely `tools/art/kasino`. Suterén patrí k budove (`VenueData.Site.whole`).
- Snímky `REVIEW_SCENE=kasino` (alebo `kasino_dom`, `kasino_okna`), GameTest `casino_house`, JUnit `CasinoTest`.

## Predpoklady (moje, dajú sa zmeniť)
- Cena 40 000 €, 8 platených ľudí, daň z hier mestu, bežné výplaty podľa 57.
- Hotové nastavenia výhier: `CasinoState.STYLES`.
- Bez modu Elite je zakladateľom majiteľ sveta alebo operátor.
- Kasíno je otvorené stále, hostia chodia hlavne od večera do rána.

## Chýba
- Hráč nemôže dať na recepcii dom ani pozemok, len akcie a firmu; mešťania domy dávajú.
- Liečba návyku na klinike, Dare ako postava, viac hráčov pri jednom pokrovom stole.
