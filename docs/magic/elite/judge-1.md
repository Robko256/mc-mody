# Sudca v hre – 1. časť: prísahy a zákon

> **Novšie (26. 12.)**: klávesy, čakania a účinok na obyčajné tvory platia podľa `docs/elite/15-clenovia.md`; „raz za deň“ a „len ľudia“ v tomto zápise už neplatia.
25. 12. 2026. Koncept: [judge.md](judge.md) (zakladateľ ho schválil 25. 12.). Kód: `elite/`, balík `sk.realms.elite.judge`.

## Dohodnuté
- Prísaha nikomu neberie vôľu. Platí až vtedy, keď súhlasia obe strany; ovládnutý alebo zastrašený človek prisahať nemôže.
- O porušení rozhoduje len to, čo hra naozaj videla (zásah, platba, tovar, vstup, sadzba dane).
- Žiadna finančná výhoda: kaucia leží v úschove a patrí poškodenému, Sudca z nej nemá nič.
- Zákon platí aj pre Sudcu.

## Ako sa hrá
1. Určí ho operátor `/elita sudca <hráč>`, alebo sa naň zakladateľ prepne v okne Členovia Elity (kláves N).
2. Krátke R použije vybranú moc, podržané R otvorí koleso; v jeho strede je Súdna sieň (prísahy, nová prísaha, moci, tribunál, ovládanie).
3. Človek z osady alebo mesta odpovie hneď podľa svojej povahy a vzťahu, hráčovi sa otvorí list s textom a rozhodne sa sám.
4. Kto prisahal, má v hlavnom menu (B) položku Moje prísahy; tam dlh zaplatí a tovar odovzdá.

## Čo sa dá odprisahať
| Prísaha | Kto | Porušenie |
|---|---|---|
| Mier | ktokoľvek s kýmkoľvek | jeden druhého zraní; ľudia osady sa pohádajú |
| Dlh | hráč hráčovi | do termínu nepríde celá suma (ráta sa každý prevod z účtovnej knihy) |
| Dodávka | hráč komukoľvek | do termínu nie je odovzdaný všetok tovar |
| Hranica | hráč | vkročí do 16 blokov od miesta |
| Daň | človek s úradom v štáte | daň z príjmu stúpne nad dnešnú (treba Governance) |

## Čísla (môj návrh, meniteľné v `Judge.Power` a `Edict`)
| Moc | Čakanie | Trvanie | Účinok |
|---|---|---|---|
| Prísaha | – | 1 až 56 dní | naraz najviac 24 živých |
| Znak porušenia | 10 s | 7 dní | ľudia, ktorí ho vidia, prestanú veriť; so zakrádaním odpustí |
| Zverenec | raz za deň | 7 dní | útočník dostane späť 25 % rany, najviac 5× za deň; naraz traja; skončí, keď zverenec zraní človeka |
| Súboj | raz za deň | 5 min | kruh 8 blokov, nikto nezasiahne; hráč prehru prežije a tri dni dlhuje mier |
| Vlastný záväzok | 5 min | 60 s | v kruhu 3 blokov rany o 40 % menšie; vykročením skončí |
| Tribunál | raz za 3 dni | 2 min | kruh 12 blokov, najviac 4 zo 6 pravidiel |

Splnená prísaha dá obom na deň rýchlejšiu prácu a šťastie. Trest za porušenie si strany dohodnú vopred: znak, slabosť alebo úder, ktorý nikdy nezabije.

## Poistky
- Kaucie sa skladajú naraz; ak jedna strana nemá dosť, nestrhne sa nič. Vyplatiť sa dajú len raz (kľúč transakcie `elite:oath:<číslo>`).
- Prísahy sú záznamy v `Judge`, prežijú vypnutie aj odvolanie Sudcu. Kruhy žijú len v pamäti a nemenia bloky.
- Prestrojeného Prízraka viaže prísaha ako skutočného hráča, na liste ostane falošné meno.

## Modely a snímky
`tools/art/elite/vox/council.mjs` (`sudca_*`: pečať, prasknutá pečať, ohnivko, zvitok, váhy, doska zákona), ikony a kresby `tools/art/elite/judge.py`, okno `Skin.OATH`. Snímky `REVIEW_SCENE=sudca`. Len testy Sudcu: `./gradlew :elite:runGameTestServer -PgameTests=realms_elite:judge_*`.

## Ešte nie je
Tajné prísahy, zmluvná kancelária a iné podniky, palác v Astráli, voľba pomsty poškodeným, členstvo cez podniky.
