---
name: realms-vizualny-styl
description: Povinný spoločný vizuálny štandard REALMS pre originálne detailné 3D modely, textúry, ikony, animácie a herné náhľady. Použi pri každom novom alebo upravovanom bloku, predmete, nábytku, stroji, zbrani, artefakte, zbroji, bytosti, lodi a modeli vo všetkých moduloch.
---

# REALMS – vizuálny štýl a kvalita 3D aktív

## Povinný výsledok (všetky moduly, nie iba Magic)
Zakladateľ požaduje prepracovanú kvalitu porovnateľnú s profesionálne spracovanými Minecraft modmi, pri zachovaní vlastnej identity REALMS a výkonu. Funkčný kód s povrchným modelom nie je dokončená mechanika. Dočasný placeholder označ jasne a neprezentuj ako hotový asset; pred odovzdaním ho nahraď, alebo zdokumentuj výslovne schválenú výnimku.
- Každý funkčný blok/predmet má rozpoznateľnú siluetu a vizuálny účel. Nevyrábaj banky, pracoviská, nábytok, oltáre, stroje alebo unikátne zbrane len ako základnú pretextúrovanú kocku, pár hranolov či generickú plochú ikonu.
- Najprv art direction: funkcia, mierka voči hráčovi, materiály, tvar, hlavný vizuálny detail, farby a spôsob používania. Referencie na iné mody slúžia len na úroveň kvality; nekopíruj ich konkrétne tvary, textúry ani aktíva. Navrhuj originálne modely.
- Geometria má skutočnú hĺbku: vrstvené konštrukcie, odsadené panely, rámy, stupňovité hrany, drážky, kovanie, spoje, úchyty, mechanické a dekoratívne detaily tam, kde zodpovedajú predmetu. Siluetu rieš spredu, zboku, zozadu aj zhora; detaily nesmú byť len namaľované na ploche, ak majú mať objem.
- **Kvádre a textúra pred voxelmi** (zakladateľ 29. 12.): tvar rieš niekoľkými premyslenými, natočenými kvádrami a kresbou v textúre, nie skladaním z množstva miniatúrnych kociek. Ak sa kvádre nedajú pomenovať (stehno, plece, čepeľ), je ich priveľa. Štandard kvality: Alex's Mobs, Mowzie's Mobs, Ice and Fire; ich aktíva sa nekopírujú.
- Šetrenie výkonu znamená odstránenie neviditeľných plôch, zbytočných prekryvov, opakovaných materiálov a neodôvodnených render passov, nie automatické zjednodušenie každého objektu na pár kociek. **Pôvodný univerzálny cieľ ≤12 kociek na blok je zrušený.** Počet prvkov urči podľa vizuálnej náročnosti, množstva inštancií a merania; nikdy nepridávaj geometriu len kvôli číslu.
- Textúry musia byť zámerne navrhnuté ako pixel art: správne UV, konzistentný smer svetla, materiálová štruktúra, zmysluplný kontrast, ohraničené svetlé a tmavé plochy, lokálne opotrebenie a dekorácie. Žiadny automatický šum ako náhrada dizajnu, náhodné farby, fotky ani plochá jednofarebná textúra na komplexnom predmete.
- Jednoduché bloky zostávajú vizuálne jednoduché, no kvalitné. Funkčné aktíva a unikátne predmety majú vyššie požiadavky. Model musí vyzerať ako konkrétna vec, nie generický stroj či hranol s iným názvom.

## Postavy ľudí: jednoduchý štýl (zakladateľ 26. 12., má prednosť pred všetkým nižšie)
Ľudia mesta, osady a budov vyzerajú ako Vládca svorky (Lovec), teda ako súčasť Minecraftu. Podrobné modely ľudí zakladateľ odmietol: „nechcem už nikdy takéto postavy“.
- Proporcie hráča, jeden bod textúry na jeden bod modelu, 3 až 4 farby, jeden výrazný prvok (klobúk, plášť, zástera, plecia).
- Drobnosti kresli do textúry, nemodeluj ich. Rozmanitosť rob farbami, účesmi a odevmi, nie počtom kociek.
- Pred ukázaním porovnaj snímku s `svorka_lovec` a s hráčom vedľa postavy. Nástroj: `tools/art/ludia/ludia.py`.

## Úrovne detailu
| Trieda | Použitie | Požiadavka |
|---|---|---|
| Basic | Opakujúce sa bloky, suroviny, drobné predmety | Dobrá čitateľnosť, nízka geometrická zložitosť, vhodný pixel art. Správne jednoduchý prvok nemusí byť umelo zložitý. |
| Functional | Nábytok, bankové pracoviská, stroje, tróny, oltáre, funkčné bloky | Vlastná silueta, skutočné 3D prvky, vrstvy materiálov, čitateľný mechanizmus a všetky viditeľné strany. Otočenie/použitie a mierka musia sedieť. |
| Signature | Artefakty Elity, unikátne zbrane, zbroje, významné bytosti, architektonické dominanty, vzácne lode | Najvyššia prepracovanosť; originálny vizuálny koncept, detailný tvar, kvalitné mapovanie textúr, v prípade potreby vlastný renderer, animované časti a cielené efekty. Nie povinné animácie pre statický predmet. |

## Štýl a textúry
- Stredovek, renesancia, fantasy. Moderná ekonomika ≠ moderný vzhľad: bankomat = kamenný/mosadzný automat s mechanizmom, terminál = ručná pečatná doska, burza = drevená tabuľa s kriedou, trezor = kovaná truhla.
- Vanilla-kompatibilný pixel art, typicky 16 texelov na blok. Väčšie 32×32, 64×64 a účelové atlasy použi pri detailných alebo rozsiahlych modeloch, pokiaľ zachovajú konzistentnú čitateľnosť a primeranú hustotu texelov. Vyššie rozlíšenie samo osebe nie je kvalita; žiadne fotorealistické HD ani hladké gradienty.
- Paleta: tmavý dub #4A2F1C–#624026, kované železo #484A50–#70747C, mosadz #B08434/#D4A84A, pergamen #E8D9B0, kráľovská modrá #2E3F6E, bordová #6E2430. Svetlo textúr konzistentné. Tematické odchýlky pre Magic, Maritime a ďalšie celky sú prípustné pri zachovaní REALMS štýlu.
- Java block JSON: rešpektuj obmedzenia cieľovej verzie, podporovaných rotácií a exportu; bez nepodporovaného mesh. Zložité entity, pohyblivé predmety a artefakty: použi vhodný existujúci kompatibilný renderer/formát a rig (napr. GeckoLib, iba ak je pre daný modul a cieľovú verziu overený). Nepridávaj zbytočnú runtime závislosť. Obsah a zdroje over podľa aktuálnej verzie MC/NeoForge.

## Povinný produkčný postup (cloud, bez desktopu)
1. Pred modelovaním si urči triedu Basic/Functional/Signature, účel, originálnu siluetu, mierku, materiály a vizuálny cieľ. U Signature priprav referenčný koncept alebo ortografický pracovný návrh; koncept nie je funkčný herný asset.
2. Vytvor a ulož editovateľný zdroj geometrie (napr. .bbmodel) v `art/<modul>/` spolu s pôvodnými PNG, autorovanými UV a použiteľným exportom. Textúry môžu byť deterministicky generované v `tools/art/` s pevným seedom, ale ručne/algoritmicky cielené detaily a vizuálna iterácia sú povinné; výstup posúď, neuplatňuj generický noise ako default.
3. Blockbench headless MCP: `bbmodel_create` (format podľa typu, pri Java bloku `java_block`), `bbmodel_add_texture` (`image`), `bbmodel_edit` (add_cube s face UV a ďalšie podporované operácie), `bbmodel_validate`. V .bbmodel nastav správny namespace, folder, particle a parent podľa typu modelu; nepoužívaj block/block parent pre každý typ bez rozlíšenia.
4. Export kompatibilný s cieľovou verziou. Pre Java blok existujúci `bbmodel_export_java_block` a exportná verzia overená v projekte; ulož do príslušného `assets/realms_<modul>/models/block/`, PNG do `textures/block/`. Pre predmety/entity/renderer zvoliť zodpovedajúci formát a registráciu. Pri Java JSON správne UV, mierka, pivots, display transformácie a odkazy.
5. Lokálny CPU náhľad existujúcim `python3 -I tools/art/preview_model.py <model.json> <png> art/<modul>/<nazov>_preview.png` ak je formát podporovaný. Blockbench render (`bbmodel_render`, `bbmodel_contact_sheet`) v cloude nefunguje ani vo verzii 1.11.0 (29. 12. nedobehol do 4 minút), neskúšaj ho znova; nepredstieraj dostupnosť ani výsledok. Bez MCP existujúci `bash tools/mcp/blockbench.sh` (stdio) a `bun run ~/.cache/realms-tools/blockbench-mcp-*/headless/call.ts --root . <tool> '<json>'`. Pri zlyhaní použi podporovaný export/zdroj, nedegraduj vizuálny cieľ.
6. Prvá kontrola a aspoň jedna cielená iterácia pri komplexných aktívach: posúď všetky viditeľné strany, siluetu, mierku, model/texture UV, orezávanie, materiálovú čitateľnosť, zmysluplnosť detailov a farebnú konzistenciu. Oprav zistené vady, znovu renderuj. Žiadny automatický "pass" bez vizuálnej kontroly.
7. Pripoj blockstate, item definition, loot/preklady a ďalšie relevantné súbory (`sk_sk` + `en_us`). Build, `AssetIntegrityTest` alebo ekvivalent, kontrola odkazov, rozmerov a kompatibility. Úspešný JSON/Gradle test nie je potvrdenie umeleckej kvality.
8. Povinný reálny náhľad zo skutočného Minecraft klienta podľa `docs/dev/review-workflow.md`: blok z viacerých strán a vedľa hráča/vanilla mierky, zbraň či predmet v inventári, v ruke v prvej a tretej osobe, funkčný objekt vo všetkých významných stavoch; animácie over snímku po snímke (`realms-animation-direction`). Existujúci review artefakt, nie nová aplikácia. Ak priamy klient konkrétny pohľad nepodporuje alebo test zlyhá, výslovne to povedz, pridaj najlepší dostupný overený náhľad a zaznamenaj chýbajúci test. Koncept, CPU render a snímku z reálnej hry zreteľne odlišuj.
9. Zakladateľ dostane jeden použiteľný review výstup s ID modelov, názvom, triedou, skutočnými náhľadmi a krátkym popisom nevyriešených problémov. Pri neschválených Signature aktívach neoznač finálny vizuál za schválený. Zakladateľ nemusí manuálne modelovať.

## Výkon a kompatibilita
Statické bloky preferuj ako bežné baked modely; dynamické renderery len tam, kde majú viditeľný účel. Obmedziť neviditeľnú geometriu a zbytočnú animáciu/rendering mimo dosahu, rozumne používať atlas a transparentnosť. Nepotrebné magické efekty vypínateľné alebo škálovateľné. Výkon komplexných modelov pri typickom počte inštancií meraj oddelene od umeleckej kontroly; FPS/MSPT na MacBooku Air M4 neuvádzaj bez merania. Nezvyšuj limity serverových entít kvôli vizuálu.

## Hotovosť a opravy existujúcich modelov
- Nový/menený model: vyššie uvedený štandard je podmienka dokončenia. Ak render bez detailu iba funguje, pokračuj v práci, nie v odovzdaní.
- Staršie povrchné modely: pri najbližšom relevantnom míľniku identifikuj, prioritizuj a navrhni redizajn podľa významu pre hráča; nerob nevyžiadaný plošný prepis na úkor aktuálneho míľnika. Ponechaj stabilné ID, kompatibilitu sveta a existujúce mechaniky.
- Všetky nové aktíva originálne, právne použiteľné. Nekopíruj cudzie modely/textúry; vanilla modely len ako povolené referencie/parent. Pri externých nástrojoch over licencie a kompatibilitu.
