# 34 – Fáza 2, míľnik 4: noviny, magnáti, postavenie a cisárska pečať

> Zmenené 22. 12. 2026, platí [36](36-uzavretie-economy.md): magnáti týždenne míňajú v meste.

**Stav 22. 12. 2026: schválené zakladateľom a v main (PR #21).** Zadanie a rozhodnutia zakladateľa sú v [32](32-zvysok-economy-navrh.md). Čísla sú v `realms_economy-noviny.toml`, ladia sa až v audite.

## Čo pribudlo
| Vec | V hre | Kód |
|---|---|---|
| Vydavateľstvo | firma typu Vydavateľstvo a blok **Tlačiarenský lis** (3×4) | `power/PressBook`, `power/NewsDesk` |
| Predaj novín | **Stánok s novinami**, **Plagátová tabuľa**, výtlačok ako predmet | `PressBook`, `PressRenderer` |
| Správy vopred | **Holubník** a spravodajská licencia | `PressBook.early` |
| Magnáti | rebríček v novinách, príchod kočom, akcie na burze | `power/MagnateBook`, `world/MagnateVisits` |
| Prevzatie firmy | Burza, záložka Moja firma | `MagnateBook`, `ExchangeScreen` |
| Postavenie | blok **Šachový stôl** (3×3 plochy) | `power/StandingBook` |
| Zásahy operátora | predmet **Cisárska pečať** | `power/SealBook`, `power/Numbers` |

## Noviny
- Vydanie vyjde každé 2 dni. Mestské noviny existujú vždy, vychádzajú samé a patria mestu. Ďalšie zakladajú len hráči.
- **Správy sú vždy pravdivé:** každá vzniká z udalosti alebo čísla v hre. Vydavateľ vyberá titulku a môže pridať komentár k banke, ktorý je v novinách označený. Keď sa komentár do 14 dní nepotvrdí, klesne dôvera čitateľov.
- **Čitateľ sa nerozhoduje len podľa ceny.** Rovnaký vzorec ako pri predajniach: kvalita (redaktori a ich zručnosť), dôvera, sieť stánkov, reklama a cena. Najčítanejšie noviny si preto môžu pýtať viac než mestské.
- Príjem je predaj, predplatné, inzeráty a plagáty. Inzerát si firma kúpi, len keď sa jej pri danom počte čitateľov oplatí. Reklama predajní z míľnika 3 ide vydavateľom podľa toho, koho mesto číta.
- S licenciou a vlastným holubníkom sa redakcia o udalosti dozvie o deň skôr.
- Rebríček najbohatších je strana v novinách. Samostatný magazín nie je.

## Magnáti
- Traja: Barón Kráľ (agresívny), Eleonóra Zlatá (finančníčka), Klement Dunaj (obchodník). Majú skutočné účty, dlhy a akcie, môžu skrachovať a ich firmy idú do dražby.
- Každý deň v náhodnú hodinu hodí hra za každého kockou. Šanca závisí od povahy, peňazí a príležitosti: môže urobiť dva ťahy za deň, alebo dva týždne nič.
- Vedia kupovať a predávať akcie, zlacniť pod cenu konkurencii, dať verejnú ponuku na firmu, poslať ponuku hráčovi a požičať mu.
- Kto prekročí 30 % akcií, musí ponúknuť rovnakú cenu všetkým. Majiteľ má na obranu 7 dní: dokúpiť na 50,1 %, požiadať spojenca, vyplatiť dividendu, alebo predať. Firmu mimo burzy prevziať nemôžu, môžu ju len chcieť kúpiť.
- Hráč im môže navrhnúť spoločný nákup, pýtať pôžičku alebo dohodu o pomoci.

## Šachový stôl a pečať
- Stôl môže mať každý hráč a **len ukazuje**: podiely na trhu, miesto v meste, dôvod zmeny, porovnanie a históriu 28 dní. Svetlé figúrky sú majetok hráča, tmavé súperov.
- Pečať použije **len operátor** (alebo majiteľ sveta pre jedného hráča). Server to overuje pri každom zásahu. Nedá sa vyrobiť ani kúpiť, dáva sa príkazom `/give`.
- **Čísla:** ceny, zásoby, dopyt, banky, firmy, burza, ľudia a mesto. Hodnota sa vráti trhu, drží zvolený počet dní, alebo sa zamkne.
- **Vývoj:** cieľ, počet dní, cesta (rovno, kolísať, skokom), istota a dôvod v novinách. Rovnako sa určí výsledok: prevzatie, ťah magnáta, krach, splatenie úveru.
- **Udalosti:** šesť druhov v troch silách. **Informácie:** čo hráči nevidia. **Denník:** každý zásah ostane zapísaný a dá sa vrátiť, zmazať sa nedá.
- Peniaze na účtoch sa menia len zápisom „zásah operátora“ v účtovnej knihe, takže kniha vždy sedí.

## Predpoklady (rozhodnuté bez zakladateľa, dajú sa zmeniť)
- Stánok a tabuľu si vydavateľ priradí kliknutím so Shiftom. Nepriradené patria mestu.
- Magnát s kočom príde k registru firiem, keď je majiteľ firmy blízko, a po odpovedi odíde. Postavy sa neukladajú do sveta a nedajú sa zabiť. Kto pri registri nie je, nájde ponuku v rebríčku.
- Podiely a dôvera sa píšu v celých percentách, desatiny majú len úroky.
- Šachový stôl zaberá 3×3 bloky, v návrhu bol nakreslený o pätinu väčší; väčší by zasahoval do susedných blokov.

## Uloženie
`realms_economy_power.dat` (stav bez peňazí). Peniaze sú len v účtovnej knihe. Denná dávka beží v `EconomyService.advance`, ťahy magnátov sa v nej naplánujú a cez deň sa už len vykonajú.
