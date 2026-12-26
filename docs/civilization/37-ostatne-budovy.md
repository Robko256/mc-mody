# Ostatné budovy osady v novom štýle

Zakladateľ 26. 12. o 16:55 „všetko dorob“ a o 17:49 „chcem všetko“: zvyšných 21 budov dostalo rovnaký vzhľad (moderný stredovek a antika) ako domy z [34](34-mestske-domy-a-ulice.md) a verejné budovy z [35](35-verejne-budovy.md). Starý vzhľad má už len Hlavné mesto, to je zámerne iné.

## Ako je to v hre
- **Služby a úrady** (mramor, omietka mesta, strecha z teplej medi (zelenú zakladateľ nechce)): **tržnica** je otvorená hala so stánkami a hodinovou vežičkou; **kostol** má stĺporadie, kupolu nad oltárom a zvonicu; **škola** dve triedy a knižnicu; **akadémia** sieň s kupolou cez dve podlažia; **ošetrovňa** dve izby po troch lôžkach; **úrad** prepážky a archív; **strážnica** cimburie a vežu, z ktorej sa vychádza na strechu.
- **Dielne** (hrazdené, škridla mesta): **pekáreň** s výkladom a pecami, **kuchyňa** ako jedáleň s dlhými stolmi a verandou, **pivovar** s kaďami a šenkom, **kováčňa** otvorená do ulice, **píla** s vodným kolesom, **kamenárstvo** s dvorom a rozrobenou sochou, **staviteľ** so žeriavom, **sklad** s dvoma podlažiami regálov a kladkou.
- **Vidiek a voda**: **statok** so silom a ohradou, **lesník** v zrube, **baňa** s ťažnou vežou a štôlňou, **cintorín** s chrámikom, **prístav** s majákom a člnom, **lodenica** s rozostavanou loďou.
- Každé zo šiestich zameraní má svoje farby, tvar budovy je rovnaký.
- Budovy v uložených svetoch stoja ďalej v starom vzhľade (`stavby/stare.txt`), nový vidno na nových stavbách.

## Predpoklady (nerozhodnuté)
- Ošetrovňa má 6 lôžok (predtým 3), toľko, koľko ľudí obslúži jeden liečiteľ. Sklad má 48 regálov (predtým väčšinou 22).
- Cena vychádza z blokov: kostol, akadémia, kuchyňa, píla a statok sú lacnejšie, tržnica, škola, ošetrovňa, strážnica, sklad a prístav drahšie. Staviteľ a sklad teraz potrebujú aj hlinu a piesok.
- Na streche tržnice, v krovoch a nad stropmi sú uzavreté duté miesta, nechodí sa tam.

## Nástroje
`tools/art/civ/osada.py [druh …] [zameranie …]` (tri základy `hala`, `mestiansky`, `palac` a pomocná `tower`; nábytok rieši samo) → snímky `REVIEW_SCENE=nove` → `katalog.py`. Jedno zameranie aj s interiérmi `nove_trade`, jeden druh `nove_church`. Každý plán postaví a zbúra GameTest `civ_build_every_plan`.
