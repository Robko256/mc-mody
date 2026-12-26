# Ľudia mesta: moderný stredovek a antika

Koncept: `art/civilization/koncept` – ľudia `ludia.js` a `praca.js`, domy `mesto.js` a `domy.js`, ulica `ulica.js`; obrázok urobí `ludia.cjs`. Ľudia sú v hre, domy a ulice tiež ([34](34-mestske-domy-a-ulice.md)).

## Dohodnuté (zakladateľ, 26. 12.)
- Doterajšia populácia je „riadna bieda“: čakal pestrú spoločnosť, nie dedinu.
- Vybral **Moderné veľkomesto**: obleky, uniformy, streetwear, subkultúry, bohatí aj chudobní, ľudia z celého sveta.
- K prvému konceptu: „hneď lepšie“, ale **bez telefónov** a zasadiť do staršej doby – **moderný stredovek a antika**.
- Páry rovnakého pohlavia len mužské, gayovia sú vzdelanejší a majú navrch (docs/civilization/31).
- 26. 12. 11:30 na karte „Spraviť takto ľudí aj mesto v hre?“ vybral **Ľudia aj domy**: najprv ľudia, potom domy a ulice osady.

- 26. 12. 14:36 po snímkach z hry: podrobné modely ľudí **zamietol** („nechcem už nikdy takéto postavy“). Ľudia majú byť **jednoduchí ako Vládca svorky**; pridávať sa smie len to, čo sedí do hry. Obrázky konceptu platia pre druhy ľudí a farby, nie pre mieru detailu.

## Pravidlo štýlu postáv (povinné)
- Proporcie hráča, jeden bod textúry na jeden bod modelu, málo veľkých kvádrov, 3 až 4 farby a **jeden výrazný prvok** (klobúk, plášť, zástera, plecia).
- Tvár je nakreslená, nič z nej netrčí. Gombíky, lemy, opasky a šnurovanie sú body v textúre, nie kocky.
- Stráži to `WardrobeTest.people_stay_simple`.

## Pravidlo vzhľadu
Strih, postoj a povolanie sú moderné, materiál a predmety staré (koža, mosadz, plátno, zamat, sklo). Žiadna elektronika ani plast. Telefón nahrádza vosková doska, list alebo zvitok, notebook počítadlo, slúchadlá lutna. Domy: antické stĺporadie, hrazdené domy a tehlová gotika, všetky s veľkými výkladmi.

## Ako je to v hre
- Odevy 71, účesy 38 a holá hlava, veci do rúk 20, 28 farieb odevu v troch skupinách (tmavé, sýte, svetlé), farba vlasov 8 a 6 odvážnych, odtieň pleti 8 s jemnými prechodmi. Všetko sa odvodí z `Look`, uložené svety sa nemenia.
- Kto čo nosí, aký má účes a čo drží: `economy/client/people/Wardrobe` (jediné miesto). Povolanie = vrstva odevu z `Outfits`. Nový odev: riadok `add(...)` v `tools/art/ludia/ludia.py`, meno do `Wardrobe`, prepočítať.
- Tvary: `PersonMesh` číta `people.bin`, jedna textúra `textures/entity/people.png` pre všetkých. Plocha má buď vlastnú farbu, alebo priehradku (pleť, vlasy, tri farby odevu, oči).
- Pohyb: `PersonModel` má kosti vanilla človeka; sukne a kabáty sa ohýbajú pri chôdzi aj v sede, vec v ruke zmizne, keď človek drží skutočný predmet, sedí alebo spí.
- Prepočet: `python3 -I tools/art/ludia/ludia.py` (asi sekunda, nič ďalšie netreba).
- Snímky: `REVIEW_SCENE=odevy` (civilization). Strážia to `WardrobeTest`.
- Večer v kamennom paláci (tanec, hudba) ostáva na starom modeli s vrstvami `postavy.py`.
