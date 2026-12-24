# Opravy z prvého herného testu a sprievodca (24. 12. 2026)

Pripomienky zakladateľa z testovania (body 1–36 v pamäti projektu) a čo sa s nimi stalo vo vetve `claude/project-thread-u01tmv`. Opravy času, dverí, dropov, poistenia a knihy kdekoľvek sú v PR 52.

## Dohodnuté (slová zakladateľa)
- Chýbajú vysvetlenia a tutoriály, ako hrať módy.
- Po založení firmy čaká, že pult predajne dostane. Jedna karta, ďalšie za poplatok. Majiteľ banky chce určovať cenu karty, terminálu, poplatok z platby a limit bankomatu, a chce odhad klientov.
- Pečať: ľudské názvy, najprv meno firmy, vlastná banka a firmy prvé, trh prehľadnejší, ovládanie fondov.
- Moja firma na burze: podiel v %, nie počet akcií.

## Návrh (moje predpoklady, dajú sa zmeniť)
- **Sprievodca REALMS**: kniha pri prvom prihlásení (spolu s Trhovým stánkom), príkaz `/sprievodca`. Záložka = kapitola (Začiatok, Firma, Investície, Magnát, Osada, Štát). Kroky sa odškrtnú samy zo stavu sveta, nič sa neukladá. Ďalší mod pridá kapitolu cez `sk.realms.economy.guide.Guide.add`.
- **Skoré peniaze**: Trhový stánok v batohu od začiatku; mesto kupuje drevo, kameň, pšenicu, chlieb a železo. Diamanty ostávajú rýchlejšou cestou.
- **Karta**: platná je vždy jedna. Nová stojí poplatok a staré karty tej istej banky sa z batohu odstránia.
- **Banka hráča**: štyri nové polia v Produktoch; hodnota „ako Mestská“ (−1) preberá nastavenie mesta. Stropy: terminál 100 000 €, poplatok z platby 10 %, limit bankomatu 1 000 000 €. Obrazovka ukáže rozsah poľa a odhad klientov pri dnešnej ponuke.
- **Výbava firmy**: po založení dostane hráč blok, s ktorým firma pracuje (pult, lis a stánok, pobočka a bankomat, mapový stôl a zápisník, burza, strom holdingu, register, brána trhoviska, tabuľa obchodu).
- **Strop zamestnancov** 50 ľudí na firmu je vidno na obrazovke Ľudia a hra odmietne viac s dôvodom.
- **Cena podnikov** sa ráta z peňazí domácností vrátane odpracovaných nevyplatených miezd, takže banka v prvom týždni nie je za polovicu.
- **Pečať**: trh má výber Ceny, Zásoby, Dopyt a abecedné poradie; subjekty hráča sú prvé; pri burze pribudla hodnota, vstupný a správcovský poplatok fondov.

## Nerobené (treba rozhodnutie alebo návrh)
Kreditné karty (zlatá, platinová), vlastné plagáty hráča, PIN trezoru, guvernér s viac možnosťami, lev a stĺpy CB ako jeden model.
