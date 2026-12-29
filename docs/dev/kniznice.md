# Katalóg knižníc a modov (25. 12. 2026)

Pre Minecraft **26.1.2**, NeoForge **26.1.2.130**, Java 25. Verzie a licencie sú z Modrinth API z 25. 12. 2026.
„Skúšané“ = beží v našom kóde a prešlo testami. Všetko ostatné je overené len podľa údajov vydavateľa, **nespúšťané**.

Pravidlo: do modu ide knižnica, len keď odstráni našu prácu a zvládne ju lepšie. Verzie sú na jednom mieste, v `gradle.properties` (ID verzie z Modrinth). Postup pridania: skill `realms-kniznice`.

## Schválené (v module)

| Knižnica | Verzia | Licencia | Kde | Na čo | Stav |
|---|---|---|---|---|---|
| GeckoLib | 5.5.3 | MIT | Economy (Dare v kasíne), Civilization, Elite, Religion, World | animované bytosti a predmety s kosťami | skúšané |
| Player Animation Library | 1.2.10 | MIT | Economy (pribalená, používajú všetky moduly) | gestá, postoje a premeny postavy hráča | skúšané |
| TerraBlender | 26.1.2.0.3 | LGPL-3.0 | World (pribalený) | pridanie vlastných krajov do sveta vedľa krajov hry | skúšané |

GeckoLib a Player Animation Library si nekonkurujú: prvá hýbe bytosťami, druhá telom hráča. Obe čítajú rovnaký formát animácií z Blockbenchu.

## Voliteľné (hráč si môže pridať, nič od nich nezávisí)

| Mod | Verzia | Licencia | Prínos |
|---|---|---|---|
| Sodium, Lithium | 0.9.4, 0.24.7 | Polyform Shield, LGPL-3 | výkon; Sodium sa nesmie pribaliť |
| FerriteCore, ImmediatelyFast, ModernFix, EntityCulling | 9.0.0, 1.15.4, 5.29.1, 1.12.3 | MIT, LGPL-3, LGPL-3, vlastná | pamäť a kreslenie |
| spark | 1.10.199 | GPL-3 | meranie výkonu na cieľovom stroji |
| JEI, Jade | 29.54, 26.1.12 | MIT, CC BY-NC-SA | recepty a popis bloku |
| Sound Physics Remastered, AmbientSounds | beta, 6.3.6 | GPL-3, LGPL-3 | ozvena a okolie |
| Xaero's Minimap a World Map, JourneyMap | – | všetky práva vyhradené | mapa sveta; naše mapy štátov sú vlastné |
| Macaw's Furniture | 3.4.2 | všetky práva vyhradené | stoličky v našich budovách (docs/economy/55), **skúšané** |
| Paladin's Furniture + Balm | 26.1.2-v1.5.1, 26.1.2.16 | kód LGPL-3, modely Polyform Shield | kreslá v našich budovách, **skúšané** |
| Macaw's Windows, Lights and Lamps | 2.4.2, 1.1.5 | všetky práva vyhradené | na vlastné stavanie; naše budovy ich nepoužívajú, spustenie skúšané |
| Supplementaries + Moonlight | 4.0.4 beta, 4.4.5 | vlastná | na vlastné stavanie, spustenie skúšané |
| Chunky | 1.5.116 | GPL-3 | vygenerovanie sveta dopredu |

## Kandidáti (vziať, až keď ich bude potrebovať zadaný míľnik)

| Oblasť | Kandidát | Licencia | Kedy |
|---|---|---|---|
| Šperky mimo batohu | Curios 15.0.1 | LGPL-3 | šperky zakladateľa |
| Rozum bytostí | SmartBrainLib 2.0.3 | MPL-2 | keď bude mať svorka alebo osada zložitejšie správanie, dnes stačia ciele hry |
| Generovanie sveta | Lithostitched 1.8.1, TerraBlender beta, Moog's Structure Lib 4.1.1, YUNG's API 6.1.3 | MIT, LGPL-3 | modul World |
| Brnenie s vlastným tvarom | Armor Model API 1.1.2 | MIT | keď pribudne nosené brnenie |
| Pevné tvary stavieb | FramedBlocks 11.4.1 | LGPL-3 | zariadenie stavieb |
| Mody pre balík | KubeJS beta, LootJS 4.0.0 | LGPL-3 | ak vznikne modpack |
| Stavanie | WorldEdit 7.4.3 | GPL-3 | len pri vývoji |

## Zamietnuté

**Mody na premenu tela** (26. 12.): Woodwalkers 8.2 (MIT) a ReMorphed 8.0 (LGPL-3) telo len vymenia, premena sa nedeje; Morph (LGPL-3.0) ju má, ale nie pre 26.1.2. Argos má vlastný morfing `elite/reign/client/Morphs` + `Flesh`.

| Mod | Dôvod |
|---|---|
| owo-ui | pre 26.1.2 existuje len pre Fabric a Quilt |
| LDLib2 | pre 26.1.2 je a má licenciu LGPL-3. Všetky naše obrazovky už stoja na `FramedScreen`, `Ui` a `Skin`; prechod by prepísal desiatky okien a zmenil schválený vzhľad bez prínosu, ktorý by hráč videl. Chýbajúce časti dopĺňame do nášho rámca (naposledy `Wheel`) |
| Modern UI, UniGui, MCJtyLib | druhý rámec popri našom |
| Photon 2 | licencia CC BY-NC-SA sa neznáša s GPL-3.0; efekty sa kreslia ručne v hre |
| Veil, Lodestone, Citadel, Accessories | nemajú verziu pre 26.1.2 |
| AzureLib | robí to isté čo GeckoLib |
| Spell Engine, Spell Power | GPL-3, ale prinášajú vlastné kúzla a pravidlá; naše moci majú schválené pravidlá na serveri |
| Patchouli | návody mimo hry; máme sprievodcu v hre |
| DecoCraft, Fantasy's Furniture, Structure Gel, Rechiseled | všetky práva vyhradené; prvé dva sa spustia, ale štýlom k nám nesedia |
| Handcrafted, Another Furniture, Chipped, LittleTiles, Presence Footsteps | bez verzie pre NeoForge 26.1.2 |
| Mowzie's Mobs, Alex's Mobs, Ice and Fire | bez verzie pre 26.1.2; ostávajú len ako vzor kvality, nič sa z nich nepreberá |
| Kleiders Custom Renderer | bez verzie pre 26.1.2, všetky práva vyhradené |

Na Modrinth sa nenašli (môžu byť inde, **neoverené**): FTB Library, Quests, Teams a Chunks, Structurize, Baritone, MrCrayfish Refurbished Furniture, Chisels & Bits.

## Spoločné základy REALMS

Samostatný mod „Core“ nevznikol: všetky moduly už závisia od Economy, takže spoločné časti sú v nej.

| Základ | Kde | Čo dáva |
|---|---|---|
| Okná | `economy/client/ui` (`FramedScreen`, `Ui`, `Skin`, `Parts`) | jednotný vzhľad |
| Koleso výberu | `economy/client/ui/Wheel` | koleso pre ľubovoľný počet volieb: myš, čísla aj koliesko, časomiera, veľkosť podľa rozhrania |
| Pohyb postavy | `economy/motion` (`Motion`, `Gesture`), `economy/client/motion/Motions` | 19 spoločných gest, postoje a prelínanie; jediné miesto, ktoré pozná Player Animation Library |
| Animácie | `tools/art/motion` | zápis animácií v Pythone, výstup vo formáte Blockbenchu |
| Zvuky | `tools/art/sound` | vlastné vypočítané zvuky bez cudzích nahrávok |
| Človek | `economy/mind`, `economy/people` | povaha, nálady a podoba ľudí |
| Kocky | `elite/client/voxel` | modely z malých kociek a ich rozpad pri premene |
