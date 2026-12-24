# 49 Guvernér radí a vlastný plagát (24. 12. 2026)

Podklad: body 4 („guvernér len informuje, má vedieť viac“) a 32 („plagáty si chcem vyvesiť sám“) z herného testu zakladateľa.

## Ako som to vyložil (Claude, zakladateľ nepotvrdil)
- **Guvernér radí.** Stôl guvernéra otvorí v knihe Centrálnej banky novú záložku **Rada**:
  - odhad sadzby po ďalšom rozhodnutí (z cien od posledného rozhodnutia, rovnaké pravidlo ako skutočné rozhodnutie) a veta guvernéra, čo z toho plynie pre úver a sporenie,
  - najvyšší úrok na sporení a najlacnejší úver v meste (pre známku hráča) s menom banky,
  - známka hráča v registri a čo s ňou.
  Guvernér nič nemení, sadzbu ďalej určuje pravidlo. `CentralSnapshot.Advice`, `CentralBankService.advice`, `CentralBookMenu.ADVICE`.
- **Vlastný plagát.** Hráč s predajňou klikne na Plagátovú tabuľu: prvý klik povie cenu, druhý do 5 až 10 sekúnd plagát kúpi z účtu firmy. Visí 7 dní a dvíha dosah reklamy predajne o 25 bodov zo 100 (`ShopBook.POSTER_REACH`, `Shop.posterUntil`). Na tabuli vydavateľa platí jeho cenu a peniaze idú vydavateľovi, na mestskej tabuli platí bežnú cenu mestu. Naraz jeden plagát na predajňu. `PowerService.aboutBoard`, `PressBook.ownPoster`, tip „Vlastný plagát“ v kapitole Firma.

## Nerobené
- Vlastný obrázok plagátu (tabuľa ukazuje doterajšie tri motívy).
- Guvernér neprijíma žiadosti ani nemení sadzbu na želanie hráča.

## Overené
- GameTest `shop` (prvý klik nekúpi, druhý kúpi, kým visí, ďalší sa nekúpi, kniha sedí). Hranie `REVIEW_SCENE=karta`: snímka `gui_central_book_advice`.
