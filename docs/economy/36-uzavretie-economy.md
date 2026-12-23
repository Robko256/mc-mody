# 36 – Uzavretie Economy pred prvým hraním (22. 12. 2026)

Zadanie zakladateľa: „podme dokončiť ešte ten mod economy samotny“. Vychádza z návrhov auditu N1–N6 ([test-fable](../dev/test-fable.md)). Hodnoty sú v konfiguráciách, dajú sa zmeniť bez programovania.

**Všetko nižšie je Návrh Claude (predpoklad), platí, ak zakladateľ nenamietne.**

| Téma | Pravidlo | Kde sa mení |
|---|---|---|
| Vstup na burzu (Z4, N1) | Peniaze za predané akcie dostane **účet firmy**, nie majiteľ. NPC investori zaplatia hodnotu podľa ziskov, najviac podiel na peniazoch firmy po vstupe a nikdy viac, než firma už na účte má. Poplatok ide z účtu firmy. | `-burza.toml` |
| Ďalší predaj akcií trhu | Trh má vo firme vložené najviac toľko, koľko z jej peňazí pripadá na jeho akcie. Vyprázdnenie firmy dividendou už nezarobí. | pravidlo |
| Točené peniaze | Keď majiteľ do 28 dní pošle peniaze platiacemu hráčovi (alebo naopak), táto suma sa nepočíta do zisku. Mzda, dividenda a úrok sa za vrátené peniaze nepovažujú. | pravidlo |
| Mzda v burzovej firme | Hráč môže mať najviac **800 € denne**; vyššie mzdy sa pri vstupe znížia. | `listing.max_player_wage` |
| Výnosy fondov (N3) | Polovičné (`rate_days` 28 → 56). | `-burza.toml` |
| Magnáti (N2) | Týždenne minú 3 % hotovosti a polovicu všetkého nad 60 000 €; najviac štvrtinu remeselníkom, zvyšok mzdy chudobným a stredným domácnostiam. | `weekly_spending_bps`, `cash_cap` v `-noviny.toml` |
| Úver bez zástavy (N4) | A 60 000 €, B 25 000 €, C 10 000 €, D a E nič. Limit je spoločný pre hráča a všetky jeho firmy a platí najhoršia známka z nich. Firma dostane naďalej najviac dva týždne svojich tržieb. | `unsecured_a/b/c` v `-financie.toml` |
| Banka hráča (N5) | Pri presune účtu prejde len povinná rezerva 10 %, nie celý zostatok. | – |
| Pád hry (N6) | Pri vklade a výbere hotovosti od 1 000 € sa hneď uloží inventár aj kniha, pri odchode hráča kniha. | – |
| Účtovník (schválený v 03 a 10, chýbal) | Záložka Ľudia vo firme, 120 € denne. Raz denne napíše majiteľovi, ak firma nemá na výplaty, je v strate alebo mešká so splátkou. Nepočíta sa medzi predavačov. | `accountant_wage` |
| Recepty | Všetkých 29 receptov je od prvého prihlásenia v knihe receptov. | – |

Strop vplyvu 20 % pri fondoch v kóde už bol.

## Výsledok meraní (simulácia, nie hra)
- Dvojica s falošnými tržbami: pred opravou +170 636 €, teraz −150 € (zaplatený zápis firmy), na burzu sa nedostane.
- Domácnosti po roku bez hráčov: 212 944 € a 220 940 € (dva behy; predtým 68 000 – 83 000 €). Po štyroch rokoch 127 287 € a 145 673 €, cieľ 150 000 € sa teda natrvalo nedrží. Štyri herné roky sú asi 485 hodín hrania.
- Sporiteľ vo fondoch za rok +5 až +13 % (predtým +13 až +42 %).
- Kto kúpi a drží všetky akcie NPC firiem, zarobí za rok stále +45 až +78 %. Nechané tak, na posúdenie po hraní.
- Tvrdenie auditu, že dividendy NPC firiem platí účet trhu z ničoho, nesedí: hráčovi ich platí priamo firma.

## Známe hranice
- Bankovky podané z ruky do ruky sa sledovať nedajú; točenie peňazí v hotovosti sa zo zisku neodráta.
- Bankovky vybraté z truhlice tesne pred pádom hry: truhlica sa ukladá so svetom, nie hneď.

## Schválené v starších dokumentoch, zatiaľ neurobené
Budova CB (odložená zakladateľom), burza hráča, spojené siete kariet, faktórie v cudzine, poistenie nákladu a úverov u hráčskej poisťovne, zľavy medzi firmami holdingu, medzibankový trh, viditeľný rad ľudí pred bankou pri rune. Všetko sú rozšírenia; základná hra bez nich funguje.
