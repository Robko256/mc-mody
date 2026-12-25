# 43 – Čas ekonomiky a podnikateľský zápisník

Vychádza z prvého herného testu zakladateľa (24. 12. 2026).

## Dohodnuté (zakladateľ)

- **Spánok posúva ekonomiku.** Ruší sa pravidlo „spánok ekonomiku neposunie“ (docs/economy/20, bod 6).
- **Firmy, nastavenia a karty chce vidieť a meniť odkiaľkoľvek**, nielen klikom na blok.
- Čakanie na 7 dní pri testovaní je príliš dlhé, pretočenie má byť rýchle.

## Ako to funguje (predpoklady)

- **Hodiny** (`world/EconomyClock`): čas ekonomiky = odohraný čas sveta + prespaný a pretočený čas. Používa ich Economy, Civilization aj Governance, preto po noci ubehne rovnaký čas aj osadám (jedlo, vek, výpravy, zásielky). `/time` nič neposúva, pri vypnutej hre všetko stojí.
- **Noc** pridá presne toľko, o koľko sa posunú hodiny sveta (najviac jeden deň). Osada počas prespanej noci nepracuje, tak ako predtým.
- **Príkaz `/pretoc <dni>`** (1 až 56, len majiteľ sveta alebo operátor): jeden deň za sekundu, každý deň prebehne celý. Osady pri tom jedia zo skladu a nevyrábajú, preto sa hodí na skúšanie Economy, nie na bežné hranie s osadou.
- **Podnikateľský zápisník**, kláves **B** (dá sa zmeniť v nastaveniach ovládania):
  - *Moje firmy*: zostatok, karta firmy a podľa druhu firmy aj jej predajňa, trhovisko, vydavateľstvo, banka, kancelária, fondy, holding,
  - *Moje peniaze*: karta a terminál, úvery, poistenie, burza, obchod medzi mestami.
- **Čo ostáva pri bloku:** hotovosť, tovar z rúk (doplniť, zobrať, kúpiť), založenie novej prevádzky a tajný trezor za portrétom. Burza na diaľku ďalej potrebuje maklérsku knihu a pokyny idú cez makléra.
- Server pri každom otvorení aj pri každej akcii overí, že firma patrí hráčovi.

## Opravy z toho istého testu

- Poistený dom: keď sa oheň rozhorel znova skôr, než sa škoda opravila, poisťovňa vyradila zhorené bloky zo zmluvy a dom ostal zničený. Bloky z otvorenej škody už v zmluve ostávajú, stavbári počkajú, kým dohorí, a za nekrytú škodu príde majiteľovi správa s dôvodom.
- Veľké bloky (novinový stánok, nástenka a ďalšie) sa pri rozbití v survivale vrátia len raz. Predtým padol kus z každej časti.
- Centrálna banka a stavby `banka4`, `investicna3`, `investicna5`, `poistovna4` majú skutočné dvere. CB sa v existujúcom svete prestavia sama, hotové stavby podnikov nie (treba ich zbúrať a postaviť znova). `banka5` a `investicna2` dostali dvere pri kontrole budov (docs/economy/52).
