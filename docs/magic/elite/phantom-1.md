# Prízrak v hre – 1. časť: cudzie tváre a klamy
25. 12. 2026. Koncept: [phantom.md](phantom.md) (zakladateľ ho schválil o 03:16). Kód: `elite/`, balík `sk.realms.elite.phantom`.

## Dohodnuté
- Klame zrak, nie svet: bloky, zdravie, veci ani práva sa nikdy nemenia.
- Zakladateľa Elity neoklame nič.
- Podoba (25. 12., 07:27): členovia ostávajú prepracovaní, detaily sa neuberajú, len sa ladí a optimalizuje. Vzor vyváženosti je Nekromant a Dimenzionista.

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
`tools/art/elite/vox/{phantom,council}.mjs`: látka je z väčších kusov, tváre, masky, bludiská, mesto na hlave a váhy ostali jemné. Prízrak má 8 866 plôch (predtým 24 199), Architekt 11 399, Sudca 14 421. Dolná časť rúcha je jeden diel (`robe`), hýbe sa ako zvon. Architekt má zatiaľ len podobu, Sudca je hrateľný ([judge-1.md](judge-1.md)).

## Ešte nie je
Maškaráda, projekcia na diaľku, agentúra v podnikoch, palác v Astráli, členstvo cez podniky.
