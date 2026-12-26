# Elite 15 – dom, rezidencia a efekty bez častíc (26. 12.)

Koncept domu aj rezidencie schválil zakladateľ 26. 12. (17:33 rezidencia, 23:00 „urob to“). Nahrádza dom, sídlo, trezor a chov z `04` a `08`.

## Dohodnuté
- **Efekty nikdy nie sú častice ani ploché obrázky** (23:02): server volá `reign/Act` cez `Arcana`, obraz je 3D model v pohybe z `reign/client/Acts`.
- **Chov je zrušený** (17:16): žiadne virárium, hniezda, vajcia ani osobné veci. Mory lietajú samy v komnate domu a pod kupolou Siene siedmich, pierok má vejár neobmedzene.
- Dom bez pivnice, vo všetkom funkčný; závesy čierne so zlatou; predmety amokov na policiach. V rezidencii sochy všetkých jeho tvorov, výťah, ktorý je vidieť, a žiadny trezor.

## Dom vo svete ľudí
- Okno Elita → „Vybrať miesto pre dom“, priesvitná ukážka, pravý klik postaví. Pôvodný terén sa odloží a po zbúraní vráti (`astral/ManorService`).
- Brána a dvere výťahu sa otvárajú samy, výťah vozí ľudí (`home/MotorEntity`, `home/LiftCar`), okno mory má kľuku, závesy sa ťahajú klikom, klavír hrá, zvonček zvoláva, skrine a regály majú úložisko.
- Šestnásť predmetov na policiach v komnate (`home/Relic`): vezmeš do ruky, pravý klik privolá amoka, ktorý v predmete býva. Red Moon predmet nemá.
- Plán `tools/art/elite/astral/home.py`, nábytok `tools/art/elite/nabytok.py`. Snímky `REVIEW_SCENE=dom`.

## Rezidencia na Dvore Siedmich
- Brána na konci mosta, 28 sôch akumov na moste, 16 sôch amokov v lodi a Red Moon nad ňou. Klik sochu na chvíľu prebudí (`astral/StatueBlock`) a Argosovi povie, čo tvor vie a čoho sa bojí.
- Klietkový výťah má tri podlažia: loď, súkromné izby (kabinet s mestom na stole, knižnica, jedáleň členov, spálňa, kúpele) a Sieň siedmich pod nočnou kupolou. Trón stojí chrbtom k oknu mory.
- Mesto na stole v kabinete otvorí okno Elity.
- Plán `tools/art/elite/astral/residence.py` → `island.bin`, bloky a kamenné textúry `tools/art/elite/rezidencia.py`. Snímky `REVIEW_SCENE=sidlo`.
- Staré svety: verzia sídla 5 (`IslandUpgrade`), `island_4.bin` je predošlé sídlo. Čo si hráč postavil, ostane; obsah trezora prejde do regálov knižnice.

## Návrh (môj)
Poradie sôch, ktorý kus nábytku je kde, 60 tikov medzi dvoma prebudeniami sochy, mory najviac podľa `HomeService`.

## Neoverené
Hranie rukou, viac hráčov naraz, výkon na cieľovom stroji.
