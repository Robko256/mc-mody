# Ľudia mesta: moderný stredovek a antika

Koncept: `art/civilization/koncept` – ľudia `ludia.js` a `praca.js`, domy `mesto.js` a `domy.js`, ulica `ulica.js`; obrázok urobí `ludia.cjs`. Ľudia sú v hre, domy a ulice tiež ([34](34-mestske-domy-a-ulice.md)).

## Dohodnuté (zakladateľ, 26. 12.)
- Doterajšia populácia je „riadna bieda“: čakal pestrú spoločnosť, nie dedinu.
- Vybral **Moderné veľkomesto**: obleky, uniformy, streetwear, subkultúry, bohatí aj chudobní, ľudia z celého sveta.
- K prvému konceptu: „hneď lepšie“, ale **bez telefónov** a zasadiť do staršej doby – **moderný stredovek a antika**.
- Páry rovnakého pohlavia len mužské, gayovia sú vzdelanejší a majú navrch (docs/civilization/31).
- 26. 12. 11:30 na karte „Spraviť takto ľudí aj mesto v hre?“ vybral **Ľudia aj domy**: najprv ľudia, potom domy a ulice osady.

## Pravidlo vzhľadu
Strih, postoj a povolanie sú moderné, materiál a predmety staré (koža, mosadz, plátno, zamat, sklo). Žiadna elektronika ani plast. Telefón nahrádza vosková doska, list alebo zvitok, notebook počítadlo, slúchadlá lutna. Domy: antické stĺporadie, hrazdené domy a tehlová gotika, všetky s veľkými výkladmi.

## Ako je to v hre
- Odevy 56 (z nich 28 pracovných), účesy 23 a holá hlava, veci do rúk 21, 28 farieb odevu v troch skupinách (tmavé, sýte, svetlé), farba vlasov 8 a 6 odvážnych, odtieň pleti 8 s jemnými prechodmi. Všetko sa odvodí z `Look`, uložené svety sa nemenia.
- Kto čo nosí, aký má účes a čo drží: `economy/client/people/Wardrobe` (jediné miesto). Povolanie = vrstva odevu z `Outfits`. Nový odev: postava do `praca.js`, meno do `Wardrobe`, prepočítať.
- Tvary: `PersonMesh` číta `people.bin`, jedna textúra `textures/entity/people.png` pre všetkých. Plocha má buď vlastnú farbu, alebo priehradku (pleť, vlasy, tri farby odevu, oči). Zďaleka sa drobnosti nekreslia.
- Pohyb: `PersonModel` má kosti vanilla človeka; sukne a kabáty sa ohýbajú pri chôdzi aj v sede, vec v ruke zmizne, keď človek drží skutočný predmet, sedí alebo spí.
- Prepočet: `THREE_DIR=<three@0.170.0> node tools/art/ludia/ludia.cjs <výstup>`, potom `python3 -I tools/art/ludia/ludia.py <výstup>`. Pečenie tieňov je spoločné s kultom (`tools/art/mesh/bake.js`).
- Snímky: `REVIEW_SCENE=odevy` (civilization). Strážia to `WardrobeTest`.
- Večer v kamennom paláci (tanec, hudba) ostáva na starom modeli s vrstvami `postavy.py`.
