# Elite – zakladateľ, 1. časť (hmyz, palica, premena)

> 25. 12., 07:44: kabát s polmaskou je zrušený, ostáva jediná magická podoba Maska. Zmienky o kabáte nižšie sú história.

Mod `realms_elite` (`elite/`, balík `sk.realms.elite`), závisí od Economy (rámec obrazoviek, sprievodca, hlavné menu). Koncept: [01-concept.md](01-concept.md).

## Dohodnuté (zakladateľ, 25. 12. 2026)
Má prednosť pred staršími bodmi konceptu, kde sa líšia.
- Stavia sa najprv zakladateľ; ostatných šesť pozícií ostáva voľných (12.54).
- Premena: zahalia ho mory a motýle a potom sa zmení. Animácia z návrhu sa mu páči.
- Skiny magickej a astrálnej podoby si vyberá z vlastných obrázkov; ďalšie môžeme pridať.
- Palica hmyz len prenáša, najviac 3 kusy. Chytá ho inak.
- Hmyz nepremieňa na žiadnom oltári, je to jeho schopnosť.
- Chov má byť výrazne hlbší než v návrhu. Premenené identity sa ešte budú ladiť.
- Dimenzia: jeho časť je fialová, podľa jeho obrázka (palác na lietajúcom ostrove). Farba je údaj člena (nekromant môže mať zelenú). Sieň siedmich je v dimenzii a drží ju Supreme. Časom pribudnú rezidencie ďalších členov.
- Trezor je v dimenzii a prístup má len on.
- Názvy: kotva života (Esencia) = **amok**, kotva Autority = **ultrakuma**.
- Emócie vie vnútiť. NPC môže odmietnuť len pred premenou, po nej už nie.
- Civilná podoba: emócie a bežné schopnosti. Premena pridáva moc.
- Štít nemá. Je silný a odolný, regenerácia bežná, primeraná postaveniu.
- Trvalé odobratie schopností len pri vylúčení.
- Oslobodený motýľ už nie je z jeho chovu a stráca špeciálne vlastnosti.
- Podobnosť so seriálom nevadí, mod je interný; zmení sa, ak pôjde von.
- Smrť: návrh „prebudenie v spálni“ zamietol, rieši sa nanovo (vlákno Supreme).

## Čo je v hre
- **Mory a motýle** (`world/InsectEntity`): mora sa rodí v noci pod holým nebom a letí za svetlom, motýľ cez deň na tráve a letí ku kvetom. Občas si sadnú. Rodia sa cez `data/realms_elite/neoforge/biome_modifier/insects.json`.
- **Premena hmyzu**: zakladateľ klikne na divý kus, ten zmení farbu (mora = akuma, sýto fialová; motýľ = amok, sýto ružový), ostane pri ňom a nezmizne. Cudzí hráč ho nepremení ani nevezme.
- **Palica** (`content/CaneItem`): klik na vlastný hmyz ho vloží (3 kusy), klik do vzduchu jeden vypustí, klik v zakrádaní spustí premenu. Obsah je v zázname Elity (`core/Order`), predmet je len kópia. Privolá sa v okne.
- **Premena zakladateľa** (`world/EliteService`, `client/Swarm`): kláves V alebo palica. 86 tikov, podoba sa vymení v 48. tiku, keď je kŕdeľ najhustejší. Ostatným príde hlásenie o odchode alebo príchode hráča a nad hlavou nemá meno.
- **Magická podoba** (`client/Looks`): dva skiny s plášťom (maska a plášť, kabát a polmaska). +20 života, +8 brnenia, +4 útoku, +15 % rýchlosti, odolnosť proti odhodeniu 50 %, liečenie pol srdca za 2 sekundy.
- **Okno zakladateľa** (`client/EliteScreen`, rámec FramedScreen): Podoba, Palica, Elita. Otvára sa z hlavného menu (B).
- **Tajomstvo**: kapitolu sprievodcu ani položku menu nevidí nikto okrem zakladateľa (`Guide.secret`, `HubService.secret` v Economy).
- **Určenie zakladateľa**: operátor príkazom `/elita zakladatel <hráč>`, uvoľnenie `/elita uvolni`.

## Návrh (moje predpoklady, neschválené)
- „Max 3 kusy“ čítam ako kapacitu palice spolu, nie 3 + 3.
- Hmyz sa chytá dotykom, najľahšie keď sedí. Sieťka ani pohár nie sú.
- Čísla sily magickej podoby sú prvý odhad.
- Po smrti sa vráti do civilnej podoby. Je to dočasné, kým sa smrť nerozhodne.
- Skiny sú zmenšené na bežný skin 64 × 64; plášť je herný plášť, dlhý kabát a tvar masky sa bez vlastného modelu nedajú.

## Neoverené a chýba
- Ruka v pohľade z prvej osoby má pôvodný skin (hra ju kreslí inou cestou).
- Skrytie zo zoznamu hráčov (Tab) nie je.
- Viac hráčov naraz a Mac neskúšané; premena je overená snímkami z klienta v cloude, nie ručným hraním.
- Chov, dimenzia, rezidencia, astrálna podoba, Autorita, Esencia a Supreme nie sú naprogramované.

## Testy
- JUnit `OrderTest` 4/4, GameTesty 5 (`elite_founder`, `elite_insect`, `elite_cane`, `elite_change`, `elite_secret`).
- Snímky: `tools/review/capture.sh elite sk_sk`. Textúry: `python3 tools/art/elite/gen.py`.

## Úroveň vzhľadu (25. 12., po pripomienke zakladateľa)

Zakladateľ 25. 12. 01:58: premena „ako z Temu“, skiny a palica „úbohé“, okno má byť v jeho motíve s motýľmi; akumy fialové, amoky ružové, sýto. Prerobené:

- **Premena** (`client/Swarm`): 190 kusov 3D hmyzu (dve mávajúce krídla, telo v smere letu), dve protibežné špirály, zámotok, záblesk a rozlet, návrat do kryštálu; znak na zemi, žiara, závoj, iskry, svetelný prach, vrstvený zvuk. Čas 86 tikov, výmena v 48. ostáva.
- **Podoby**: skiny 256×256 (4 body na bod modelu), svietiace oči a kryštál (`*_glow.png`), 3D doplnky `client/RegaliaModel` + `RegaliaLayer`: maska = golier, plecia na rukách, spona, kryštál, dlhý plášť, šosy; kabát = vlasy, polmaska, stojatý golier, viazanka, brošňa, šosy s fialovou podšívkou. Vanilla plášť sa nepoužíva.
- **Palica** (trieda Signature): 3D model `models/item/cane_hand.json` (20 prvkov, zdroj `tools/art/elite/cane.py`), kryštál svieti; v inventári plochá ikona.
- **Okno**: nový vzhľad `Skin.ELITE` v spoločnom rámci Economy (jediný tmavý vzhľad: `Skin.dark/ink/inkSoft/card`), okolo živé akumy a amoky, postava v 3D.
- Textúry: `tools/art/elite/gen.py`.

Môj predpoklad: „akumovia“ sú premenené mory a „amokovia“ premenené motýle. Ak mali byť fialové a ružové až bytosti z Autority a Esencie, farby hmyzu sa zmenia jedným riadkom v `gen.py`.

Neurobené / otvorené: zdroj `.bbmodel` palice (model je písaný skriptom, Blockbench som nepoužil); ruka z prvej osoby má pôvodný skin; skiny sú moja kresba podľa obrázkov, nie ich presný prepis; vizuál triedy Signature čaká na schválenie zakladateľa.

## 9. Druhá prerábka vzhľadu (25. 12., 02:51)
Zakladateľ: jeho postava a palica vyzerajú oproti Nekromantovi „lacno“, okná majú byť krajšie a prepracovanejšie, motýle majú byť skutočne jedinečné druhy. Táto časť nahrádza zápis o skinoch, `RegaliaModel` a palici vyššie.
- **Postava**: `tools/art/elite/vox/founder.mjs` stavia obe podoby z kociek (3 na bod), `install.py` ich zapečie do `assets/realms_elite/voxel` a textúr. V hre `client/voxel/VoxelLayer` (časti na kostiach hráča, plášť a šosy sa hýbu, vlastná ruka z prvej osoby). Schválené zakladateľom 25. 12. 03:02 na renderoch.
- **Palica**: ten istý postup, 4 kocky na bod, `client/voxel/VoxelItem`, vlastný postoj ruky (`CanePose`).
- **Druhy** (`insects.mjs`), tretia podoba podľa pripomienky z 03:28 („priveľmi detailné, skôr menej a netradičné“): asi 400 až 650 kociek na kus, najviac štyri farby na krídle, druh sa pozná podľa siluety. Mory Kosák zlatý (dve kosy), Mesačnica stuhatá (polmesiac), Plášťovka kráľovská, Perovka žeravá (samostatné perá), Prstencovka svetlooká (duté prstence), Súhvezdnica úlomková (plávajúce úlomky); motýle Chvostovka safírová, Lístkovec trojlistý, Vitrážnik ostrý, Pávooka vejárová, Plamienka ohnivá, Ľadovka vločková. Divé majú vlastné farby, premenené sú fialové alebo ružové. Druh závisí od krajiny a pamätá si ho hmyz aj palica (`Order.piece`).
- **Okno**: `tools/art/elite/gui.py` maľuje rám (Economy `textures/gui/elite`, `Skin.ELITE`), ikony záložiek, stôl siedmich a pozadie javiska z obrázka siene od zakladateľa; `vox/thumbs.sh` robí portréty a obrázky druhov z tých istých modelov. Zbierka druhov je `Order.Member.seen`.
- **Titul** v okne: „Boh emócií, premeny a stvorenia“ (rozhodnutie 25. 12. 03:12).
