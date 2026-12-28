# Šesť členov Elity: činy, klávesy a telo namiesto častíc (26. 12.)

## Dohodnuté (zakladateľ, 26. 12., 22:16 až 23:02)
- Ostatní členovia boli zanedbaní, prerobiť všetkých šiestich podľa obrázkového návrhu (`/mnt/project-files/elite/prerabka-clenov/`).
- Každá moc musí účinkovať na obyčajné tvory aj hráčov v prázdnom svete, bez Civilization. Ľudia z Civilization sú len bonus.
- Klávesy majú byť vždy na obrazovke.
- Žiadna moc nesmie stáť na časticiach: animácie postavy, morfing a poriadne 3D veci.

## Klávesy (rovnaké pre všetkých)
| Kláves | Čin | Čakanie |
|---|---|---|
| R | úder | takmer žiadne |
| G | keď ich je veľa | 14 s |
| C | úder do konca | 10 s |
| 2× medzerník | pohyb | 2 s |
| V | premena | – |
| podržané R | koleso, výber moc hneď použije | – |
| Alt + 1 až 8 | staršie moci člena | sekundy, nič nie je raz za deň |

| Člen | R | G | C | Pohyb |
|---|---|---|---|---|
| Architekt mysle | Hod myšlienkou | Bludisko | Rozobratá myseľ | Schody |
| Sudca | Reťaz | Tribunál | Rozsudok | Let na reťazi |
| Prízrak | Bodnutie zozadu | Každý je ja | Zrkadlo | Výmena miest |
| Nekromant | Sek Kosou | Ruky z hrobu | Kolos | Pod zemou |
| Vládca svorky | Pazúry | Rev | Spoločný skok | Po štyroch |
| Dimenzionista | Rez na polovice | Obrátený priestor | Zloženie | Tri skoky |

Pôvodný Tribunál Sudcu (Alt + 6) sa volá **Pravidlá kruhu**.

## Ako to je v kóde
- `elite/arts`: pravidlá na serveri. `Act` sú štyri činy a ich čakanie, `Arts` spoločné nástroje (cieľ, rana, hod, beh v čase), pravidlá členov `MindArts`, `LawArts`, `MaskArts`, `GraveArts`, `PackArts`, `RiftArts`, bábky a masky `Brawl`. Nový čin vždy cez `Arts.use`.
- `arts/client/Scenes` kreslí všetky obrazy. `Solids` zoberie skutočné kocky tela cieľa aj s textúrou, takže telo sa naozaj rozreže, rozoberie, zloží alebo rozpadne; `Boxes` sú pevné veci z kvádrov (kladivo, Kolos, reťaz, zrkadlo). **Častice sa v moduloch členov nepoužívajú vôbec.** Staršie moci majú namiesto prachu `Arts.emblem` (znak z kociek), `Arts.wave` (vlna v zemi) a `Arts.leave` (telo odíde po kusoch); duša Nekromanta je `SoulModel`.
- `ArtsClient` má klávesy a rozhranie `Side`, cez ktoré člen dodá svoje moci; `ArtsHud` je čistá obrazovka (docs/elite/17). Klávesy fungujú len členovi, Argosovi ostávajú jeho.
- Premena členov ide cez `reign/client/Morphs.member` ako u Argosa.
- Pohyby `tools/art/motion/elita.py` (`<člen>_uder`, `_dav`, `_koniec`, `_pohyb`).
- Rana vrátená útočníkovi vždy cez `Arts.back`: vybuchujúci creeper by inak zhodil hru.
- Sprievodca: kapitola „Boj členov“.

## Overenie
- GameTesty `arts_*` proti zombíkovi, kostlivcovi, pavúkovi, creeperovi a krave; videá `REVIEW_SCENE=prerabka` alebo `prerabka_<1-6>`.
- Tvory, ktoré nekreslí `LivingEntityRenderer`, obraz na živom tele neukážu, smrť áno.

## Návrh (predpoklady, nepotvrdené)
- Všetky čísla (rany, čakania, dosahy). Úder do konca zabije bežného tvora; Rozobratá myseľ preživšieho zmení na bábku.
