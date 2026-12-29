---
name: realms-pohyb
description: Animácie, premeny, efekty a zvuky v REALMS (gestá a postoje postavy, bytosti cez GeckoLib, častice, vlastné zvuky). Použi pri každej moci, premene, bytosti alebo predmete, ktorý sa má hýbať.
---

# REALMS – pohyb, premeny, efekty a zvuk

Moc bez pohybu, zvuku a viditeľného dopadu nie je hotová. Poradie: príprava tela → vrchol (efekt a zvuk v tom istom tiku) → doznenie.

Tu je technika a zapojenie. Pózy, časy a kontrola priebehu: `realms-animation-direction`. Odozva a sila úderu: `realms-game-feel`.

## Postava hráča
- Spoločné gesto: `Motion.play(hráč, Gesture.X)` na serveri, až keď sa moc naozaj podarila. Nové gesto = riadok v `tools/art/motion/gesta.py` a v `Gesture` (stráži `MotionTest`).
- Vlastná animácia modulu: `Motion.play(hráč, id)`, súbor `assets/<mod>/player_animations/*.json` z `tools/art/motion` (`kit.py` má uhly v stupňoch: ruka −90 = dopredu, −180 = hore, telo + = predklon).
- Postoj: `Motions.stance(...)`, `null` = bežný pohyb. Postoj musí ustúpiť útoku, používaniu predmetu, zakrádaniu, vode a jazde (vzor `elite/client/Poise`).
- Knižnicu animácií volá len `economy/client/motion/Motions`.

## Premeny
- Pravda (kto má akú podobu a moc) je na serveri. Obraz: `EliteNetwork.shift(hráč)` tesne pred zmenou podoby, zvyšok urobí `elite/client/Metamorph`. Každý člen má vlastný tvar rozpadu, nie len farbu. Zakladateľ sa mení po svojom (`Swarm`), sem nepatrí.
- Dĺžka 44 tikov, vlna 9–33; animácia, častice aj zvuk sa riadia týmito číslami.

## Bytosti
- Zložitejší tvor: GeckoLib (kosti, animácie z Blockbenchu, vzor `civilization` tanec). Malý tvor z kociek: `VoxelModel` s pohybom v kóde.
- Kocky s kĺbmi → GeckoLib: kostra v `tools/art/elite/vox/beast.mjs` (`KOSTRY`), `geo.py` spraví geo.json, textúru a `_glowmask`, `tools/art/motion/tvory.py` pohyby; vzor vykreslenia `beast/client/WildRenderer`. Kosti a pohyby musia sedieť (`MovesTest`).
- Zložitá postava so skosenými plochami, rúchom alebo plášťom: `elite/client/mesh` (`MeshModel.get` v `GeoModel.getBakedModel`). GeckoLib v súbore pozná len kocky, tu má kosť ľubovoľné plochy a látka sa ohýba (`bends`). Vzor: `tools/art/religion/{mesh.cjs,mesh.py}`, `tools/art/motion/kult.py`, `religion/client/CultistRenderer`. Koncept v Three.js už neštiep na drobné kocky, použi priamo jeho plochy.
- Vec držaná oboma rukami: hýb len ramenami a obomi rovnako. Palica opretá o zem sa dvíha posunom ruky, nie otočením.
- Útok zvieraťa sa hýbe len vtedy, keď jeho `aiStep` volá `updateSwingTime()`.
- Každý tvor má aspoň pokoj, chôdzu, útok alebo prejav a reakciu; krídla z radov pier, nie z dosiek.

## Efekty a zvuk
- Najviac asi 15 častíc na tik a postavu, žiadna zelená; svetlé častice (END_ROD, FLAME) len krátko. Na bielej oblohe aj v noci musí byť vidieť telo.
- Vlastný zvuk: `tools/art/sound` (výpočet, mono ogg, vrchol sedí s animáciou), titulok v oboch jazykoch. Cudzie nahrávky nie.

## Overenie
`REVIEW_SCENE=pohyb_<pozícia>` (tvory: `tvory`, kolesá: `kolesa`) `tools/review/capture.sh elite sk_sk`, potom `tools/review/video.sh elite/build/review-captures/sk_sk`. Pozri vybrané snímky z videa, nie len poslednú.
