# Kult Siedmich v hre, 1. časť (25. 12. 2026)

Mod `realms_religion` (`religion/`, balík `sk.realms.religion`, závisí od Economy a Elite). Koncept a rozhodnutia zakladateľa: `04-kult-siedmich.md`.

## Dohodnuté
- 07:49 zakladateľ schválil koncept a zadal programovanie.
- 07:54 noviny Elity a kult majú **silný prienik**.
- Z `04`: úrovne bez náhody, nenávratné dotácie, kult nikdy nie je v strate, peniaze vidno na stavbách a ľuďoch, pápež je bystrý človek, ktorému boh prikazuje. Podoby: pápež Kŕdeľ s rozpadnutou mitrou, biely kňaz s polmaskou, fanatik s maskou mory, veriaci v kapucni.

## Čo je v hre (čísla sú návrh Claude)
- Kult má len **zakladateľ Elity**. Vyberie pápeža zo štyroch najbystrejších ľudí sveta (`mind.Folk`), osadí Pečať krypty na zem a krypta sa postaví sama.
- **1. úroveň, Pivnica:** pápež sám, jeden pripravovaný človek, jeden príkaz naraz.
- **2. úroveň, Sieň mory:** stojí vyššiu zo súm 5 000 € a 5 % majetku. Treba hotovú kryptu a jedného vzatého človeka. Pribudne kňaz (príprava o 30 % kratšia), dvaja fanatici, traja veriaci, dvaja pripravovaní a dva príkazy naraz. Chatrč dostane komín, drevo a svetlo.
- **Dar** 500 € alebo 1 000 €. Po 28 dňoch bez daru klesá vplyv každý týždeň o 10 % (najmenej na 50 %), jeden človek stíchne a svietniky zhasínajú. Dlh nevzniká.
- **Príkaz** 500 €: Získať, Upokojiť, Rozhnevať, Vypátrať. Výsledok je istý, mení sa len čas.
- **Pripravený človek:** 2 až 21 dní podľa sily pocitu. Vziať si ho dá len v krypte. Vyslaný prenesie 60 % svojho pocitu na najviac 40 ľudí na 7 dní, potom má 28 dní pokoj.
- **Obrad** raz za 7 dní v noci v krypte: vplyv +15 % a dary 10 € od člena.
- **Voľnosť pápeža:** Pýta sa, Vyberá, Koná.
- Sumy sa násobia cenovou hladinou. Dotácie dostanú domácnosti NPC, peniaze nemiznú.
- Keď vstúpi zakladateľ, ľudia kľaknú a kŕdeľ okolo pápeža sa zdvihne.

## Prienik s EliNews
- Pápež dá novinám napísať pocitom (`EliteApi.ink`), okno číta zvolený pocit priamo z Elity.
- Čitatelia, na ktorých číslo zapôsobilo (`EliteApi.addPrinted`), sú medzi návrhmi na prípravu prví.
- Tajná strana novín má tri riadky o kulte (`EliteApi.addPage`).

## Kód
- `core/Cult` pravidlá bez hry, `core/CultData` uloženie, `world/CultService` všetky zmeny (server), `world/People` výber ľudí.
- `crypt/CryptPlan` stavba ako zoznam blokov, `crypt/Crypt` stavba po ôsmich blokoch za tik.
- `content/Cultist` je len podoba, neukladá sa; pravdu má `Cult`.
- Modely: `tools/art/religion/people.cjs`, `furniture.mjs`, potom `install.py`. Predloha postáv `art/religion/koncept/postavy.html`.
- Snímky: `tools/review/capture.sh religion sk_sk`. Testy: `:religion:test`, `:religion:runGameTestServer`.

## Čo chýba
- Kulty ostatných šiestich bohov (podoby sú schválené alebo navrhnuté v `04`).
- Vyššie úrovne: biskup, kardinál, arcikardinál.
- Moci ostatných členov nad pripraveným človekom. Teraz ho vie použiť len zakladateľ.
- Katolícka a grécka viera v jednoduchej podobe.
- Neoverené: hranie rukou, viac hráčov, Mac, krypta v kopcoch a pri vode.
