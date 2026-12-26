# Prízrak v hre – 1. časť: cudzie tváre a klamy

> **Novšie (26. 12.)**: klávesy, čakania a účinok na obyčajné tvory platia podľa `docs/elite/15-clenovia.md`; „raz za deň“ a „len ľudia“ v tomto zápise už neplatia.
25. 12. 2026. Koncept: [phantom.md](phantom.md) (zakladateľ ho schválil o 03:16). Kód: `elite/`, balík `sk.realms.elite.phantom`.

## Dohodnuté
- Klame zrak, nie svet: bloky, zdravie, veci ani práva sa nikdy nemenia.
- Zakladateľa Elity neoklame nič.
- Podoba (25. 12., 07:27): členovia ostávajú prepracovaní, detaily sa neuberajú, len sa ladí a optimalizuje. Vzor vyváženosti je Nekromant a Dimenzionista.
- Podoba (25. 12., 12:56, spresňuje predošlý bod): prienik v dizajne. Znaky každého člena ostávajú, ale podoby nesmú byť také náročné na detaily; najmä Prízrak, Architekt a Sudca, Dimenzionista sa len vyladí.

## Ako sa hrá
1. Určí ho operátor `/elita prizrak <hráč>`, alebo sa naň zakladateľ prepne v okne Členovia Elity (kláves N).
2. Krátke R použije vybraný klam, podržané R otvorí koleso; v jeho strede je Sieň zrkadiel (tváre, klamy, ovládanie).
3. Tvár: najviac šesť osôb. Vymyslenej sa mení meno, vek, odev aj výzor. Ľudia si pamätajú osobu, nie hráča, takže každá má vlastnú povesť.
4. Ukradnutá tvár vyzerá presne ako originál, aj obyčajný dedinčan so svojím povolaním. Keď ich niekto uvidí spolu, klam skončí.

## Čísla (môj návrh, meniteľné v `Phantom.Power`)
| Klam | Čakanie | Trvanie | Účinok |
|---|---|---|---|
| Tvár | 3 s | kým ju nezloží | zásah ju strhne a minútu sa nedá nasadiť ďalšia; každý herec kultu (docs/religion/05) čakanie skráti o 10 s, najmenej na 10 s |
| Krádež tváre | 10 s | – | dosah 8 blokov; hráča ani dieťa nie |
| Dvojníci | 40 s | 20 s | traja, príšery idú po nich; pri zakrádaní stoja |
| Falošná stena | 30 s | 60 s | zakryje priechod do 7 × 5 blokov materiálom múru vedľa; prejsť sa dá |
| Armáda | raz za herný deň | 60 s | 24 vojakov, príšery do 100 zdravia ustúpia, kým do niektorého nevrazia |
| Falošná smrť | raz za herný deň | 10 s | ostane telo, hráča nevidno; útok ho prezradí |

## Poistky
- Pod cudzou tvárou sa nedá podpísať zmluva, vybrať cudzie peniaze ani otvoriť cudzie dvere: práva idú vždy podľa hráča.
- Preludy žijú len v pamäti servera; pri odpojení, smrti a vypnutí zmiznú.
- Chat a zoznam hráčov (Tab) ukazujú skutočné meno.

## Podoby Prízraka, Architekta mysle a Sudcu
`tools/art/elite/vox/mid.mjs`: 2 kocky na bod modelu hráča, rovnako ako Nekromant. Prízrak má asi 2 900 plôch (predtým 8 866), Architekt 1 710 (11 399), Sudca 2 883 (14 421). Ostali znaky: päť cudzích tvárí a zrkadlová vesta; mesto na hlave, dve tváre, bludisko a zástavy; parochňa, páska, váhy, pás zákona a prísahy na plášti. Zmizli jemné záhyby, drobné úlomky a tenké vzory. Dimenzionista (`drafts.mjs`) stratil lietajúce úlomky, kruh za hlavou je celý a okraj plášťa pokojnejší. Staré jemné kresby Prízraka, Architekta a Sudcu ostávajú v `phantom.mjs` a `council.mjs` ako predloha. Dolná časť rúcha je jeden diel (`robe`), hýbe sa ako zvon.

## Ešte nie je
Maškaráda, projekcia na diaľku, agentúra v podnikoch, palác v Astráli, členstvo cez podniky.
