# Civilization – koncept celého modu a kontrola C1/C2

23. 12. 2026. Smer a otázky schválené zakladateľom (§0); **návrhy stavieb pre C2 čakajú na schválenie vzhľadu**, dovtedy sa nové funkcie neprogramujú.
Vychádza zo schválených smerov v [01-design](01-design.md) a 05–10; tento dokument ich skladá do poradia míľnikov
a dopĺňa požiadavky z Economy. Kde sa líši od [11-implementation-roadmap](11-implementation-roadmap.md), platí tento.
Vizuálny náhľad: artefakt „Civilization – koncept modu“ (odkaz v `docs/dev/stav.md`).

## 0. Rozhodnutia zakladateľa k tomuto konceptu (23. 12. 2026, 11:35)
**Dohodnuté:**
- Otázky 1–6: všade **A**. Radnica ako skutočná budova (založenie stolom v stane), sklad ako jedna evidencia,
  obyvateľov moby zrania a smrť až s rodinami, mesto Economy sa stane osadou hráča, malý dom = 1 staviteľ za
  1 herný deň. Napojenie na Economy áno hneď, ako to pôjde, ale **peniaze sa v Economy ešte dorábajú** (výpočty),
  preto pôjde neskôr.
- **Rodiny skôr.** Poradie míľnikov: C2 Staviteľ a prvý dom → C3 Práca a jedlo → **C4 Ľudia a rodiny** →
  C5 Remeslá, kuriéri a priority → C6 Peniaze (Economy, keď budú hotové výpočty peňazí) → C7 Mesto a správa →
  C8 Viac sídiel → C9 Háčiky pre ďalšie mody. Nadpisy v §4 nesú staré čísla; platí toto poradie.
- **Vzor je MineColonies** (ako to má fungovať a vyzerať, nie kopírovanie kódu ani aktív). Platí najmä pre stavby.
- **Štýly budov** podľa vzoru MineColonies: prepracované, ucelené sady. Náčrty troch domov v prvom náhľade
  nestačia; pre C2 treba viac návrhov stavieb rovnakým postupom ako v Economy (skutočné snímky z hry).
- **1000 obyvateľov** v meste nesmie zaťažiť MacBook: optimalizácia platí pre celý mod a každý míľnik.
- C2, C3, C5, C7, C8, C9 bez ďalších pripomienok.

**Čo si z MineColonies berieme (doplnené po preštudovaní):**
- *Sada štýlu:* každá budova existuje v každom štýle, s jednotnou paletou materiálov a tvarov. Osada má predvolený
  štýl, pri každej stavbe sa dá zmeniť. K štýlu patria aj cesty, lampy, studne, ploty, brány a mosty.
- *Budova rastie na mieste:* tá istá parcela, vyššia úroveň = viditeľne väčšia a bohatšia stavba (prístavba, poschodie,
  lepšie materiály). U nás úroveň pridáva lôžka a pracovné miesta podľa skutočného vybavenia, nie „1 obyvateľ za úroveň“.
- *Vlastné stavebné bloky* sú dôvod, prečo tie stavby vyzerajú dobre (v MineColonies Domum Ornamentum): šindeľ
  s hrebeňom a nárožím, hrazdenie vo viacerých vzoroch, stĺpy, okná, dvere, zábradlia a svetlá v materiáli stavby.
  REALMS dostane vlastnú stavebnicu týchto blokov (vlastné modely a textúry), spoločnú pre všetky mody.
- *Náhľad stavby* vo svete pred potvrdením, otočenie a zrkadlenie, zoznam materiálu u staviteľa.
- *Obyvatelia:* zručnosti rastú prácou a školou, deti dedia časť schopností rodičov, spokojnosť z jedla, bývania
  a bezpečia.
- *Čo meníme* (ostáva z 01-design): bývanie podľa lôžok, stavebné čaty, jeden sklad s evidenciou, kuriéri priamo
  v sklade, postava sa nikdy natrvalo nezasekne, menej povinných budov.

**Rozmanitosť obyvateľov a rodiny:** vzhľad (vrátane farby pleti), meno, vek a povaha sú v dátach od C1 a nemajú
vplyv na schopnosti. Od C2 sa do domu sťahuje domácnosť spolu. Páry (aj rovnakopohlavné), deti, starnutie a smrť
prídu v C4. Fantasy druhy až vo World.

**1000 obyvateľov – ako:** denná dávka nad dátami je pre 1000 záznamov lacná. Drahé sú postavy vo svete, preto:
najviac 60 postáv naraz okolo hráča (nastaviteľné), vzdialenejšie postavy chodia po sieti ciest bez hľadania cesty,
mimo dohľadu neexistujú. Domy a pracoviská sa počítajú po budovách, nie po ľuďoch. Od C3 má každý míľnik záťažový
test s 1000 obyvateľmi a číslo sa zapíše do `docs/dev/stav.md`. Kým to nie je zmerané na MacBooku, je to cieľ, nie fakt.

**Návrhy stavieb pre C2 (23. 12., čaká na výber štýlov):** malý dom (9 × 8, 4 lôžka), rodinný dom (9 × 10,
2 podlažia, 6 lôžok) a radnica (13 × 11, 2 podlažia, balkón, zvonica) v štýloch zrubový, hrazdený a kamenný.
Skutočné snímky z hry sú v náhľade konceptu. Generátor `tools/art/civ/` (PR 27, nad PR 26). Po výbere štýlov:
sklad, stavebný úrad, úrovne rastu domu a doplnky ulice; vlastné bloky do modu až po schválení vzhľadu.
Podsvetie (nevestince, alkohol, drogy) sa rieši v samostatnom vlákne, nie tu.

## 1. Kontrola C1 a rozrobeného C2 (23. 12.)

**Overené:** build, JUnit, 12 GameTestov (9 pôvodných + 3 nové), hra v cloude so scenárom snímok (25 snímok, bez chýb).

**Nájdené a opravené vo vetve PR 13:**
1. **Radnica po položení zmizla.** Kontrola miesta bežala v udalosti, ktorá prichádza až po založení osady. Hráč dostal
   zakladateľov a kroniku, ale radnica sa vrátila do ruky so správou „už máš osadu“. Testy a snímky to nezachytili,
   lebo radnicu kládli príkazom. Kontrola je teraz pred položením; pribudol test, ktorý radnicu kladie ako hráč.
2. **Kronika ďaleko od osady ukazovala prázdny sklad** a „v sklade nie je jedlo“. Teraz ukáže posledný známy stav.
3. **Hlad pri plnom sklade**, ak bol sklad v nenačítanej časti územia. Jedlo sa odpočíta, len keď sú sklady načítané.
4. **Obyvateľ si zabral posteľ hráča.** Posteľ, v ktorej má hráč bod oživenia, už do bývania nepatrí.
5. **Obyvateľ mohol odísť portálom**, piest vedel radnicu posunúť mimo osady. Oboje zakázané.
6. **Recepty sa hráčovi neukázali** v knihe receptov. Odomknú sa pri získaní knihy alebo truhlice.
7. Dokumentácia C1 tvrdila, že rozbitím radnice osada zanikne. Nezanikne, opravené. Vetva má zlúčený aktuálny main.

**Nájdené, neopravené (patrí do konceptu, nie je to chyba kódu):**
- Obrazovka radnice má vlastné pozadie a vanilla tlačidlá. Porušuje povinný UI rámec REALMS, v C2 sa prerobí.
- Radnica je jeden blok (stôl), sklad jedna truhlica. Nezodpovedá požiadavke na detailné budovy (otázka 1).
- Simulácia beží len pri načítanej radnici. Keď hráč odíde, osada stojí. Schválený smer je opačný (§3).
- Sklad je inventár bloku. Pri stovkách obyvateľov a viacerých skladoch treba jednu evidenciu (§3).
- Obyvatelia cez deň len chodia. Nemajú prácu ani dôvod, hlad nemá následok.

**Rozrobené C2 (patch, 730 riadkov):** nekompilované, bez predlohy domu, bez AI staviteľa, bez obrazovky a testov.
Jadro (poradie krokov, materiál zo skladu, vrátenie zvyškov) je použiteľné. Nevyhovuje konceptu v troch veciach:
jeden projekt a jeden staviteľ na osadu, náhľad len časticami a správami v chate, vyťažené bloky sa vracajú ako
celé bloky bez tabuľky koristi. Odporúčanie: z patchu prevziať `BuildPlan` a účtovanie materiálu, zvyšok napísať
podľa C2 nižšie.

**Nedalo sa overiť:** výkon pri stovkách obyvateľov (C1 ich nevie vytvoriť inak než príkazom), správanie na MacBooku
Air M4, hra viacerých hráčov, dlhé hranie (starnutie, desiatky dní). Hľadanie cesty v členitom teréne som videl len
na rovine scenára.

## 2. Čo je Civilization jednou vetou
Hráč založí osadu, obyvatelia mu ju stavajú, živia a rozširujú na mesto a neskôr štát. Hráč rozhoduje, čo sa má
stať; obyvatelia to fyzicky vykonajú. Hra vždy povie, prečo niečo stojí.

## 3. Základy, na ktorých stojí každý míľnik (rozhodnuté ako predpoklad)
- **Obyvateľ je záznam, postava je len telo.** Telá existujú iba v okolí hráča (predvolene do 64 blokov, najviac 80
  naraz). Ostatní obyvatelia žijú v dátach. Tak unesie hra stovky obyvateľov.
- **Osada žije, aj keď je hráč preč.** Denná dávka počíta nad dátami: práca, výroba, jedlo, stavby. Bloky, ktoré
  medzitým pribudli, sa do sveta dopíšu pri návrate. Pri vypnutej hre sa nepočíta nič.
- **Jedna evidencia zásob na osadu.** Sklad je účtovná kniha osady; bloky skladu sú prístup a kapacita a ukazujú
  skutočný tovar. Každý presun je zápis (odkiaľ, kam, kto). Nič nevzniká ani nemizne mimo zápisu.
- **Práca je autoritatívna v dátach, viditeľná vo svete.** Kuriér, ktorý sa zasekne, nezastaví dodávku: zásielka
  dorazí v čase podľa vzdialenosti a kapacity, telo sa dobehne. Schválený hybrid B.
- **Trojstupňové zotavenie postavy:** iná cesta → krátky presun na najbližší voľný bod cesty → pokračuje v dátach
  a hráč dostane v radnici konkrétny dôvod („Tomáš Kováč sa nedostane k pile: plot bez bránky“).
- **Budova = predloha + parcela + funkcia.** Každá budova má aspoň 3 varianty vzhľadu (zrubová, hrazdená, kamenná)
  a vlastné funkčné bloky. Vnútro je zariadené, osvetlené, bez prázdnych hál. Predloha sa stavia 1:1.
- **Spoločný UI rámec REALMS.** Rámec z Economy (`client/ui`) sa presunie do spoločnej knižnice zabalenej do oboch
  JAR-ov, aby Civilization bežala aj bez Economy a vyzerala rovnako. Každé miesto má vlastný rám (§6).
- **Čísla:** nikde zlomky, všade percentá; skutočné počty (ľudia, kusy, dni) ostávajú číslom.
- **Podvody sú možné, nie nalinkované.** Hra dáva príležitosť a stopu, nie návod (§8).
- Všetky čísla sú v configu a ladia sa po hraní.

## 4. Míľniky

### C1 Založenie osady – hotové, PR 13
Radnica, 2 zakladatelia, postele, sklad, jedlo, príchod obyvateľov, kronika. Stav v §1.

### C2 Staviteľ a prvý dom
- **Hráč robí:** v stavebnom úrade vyberie dom z katalógu (3 štýly × 2 veľkosti, klikom na obrázok), vo svete ho
  položí ako priesvitný náhľad, otočí a posunie, potvrdí. Do skladu donesie materiál. Môže stavať sám spolu so
  staviteľmi (blok položený hráčom sa započíta).
- **Hráč vidí:** vytýčenú parcelu s kolíkmi a tabuľou stavby (postup v %, čo chýba), lešenie, staviteľov, ktorí
  nosia materiál zo skladu a kladú bloky v dávkach. Na svahu najprv základy. Po dokončení sa nasťahuje rodina
  a na dome visí domová tabuľka s menami.
- **Správanie:** čata 1–3 stavitelia, každý má svoju časť stavby. Pri chýbajúcom materiáli pokračujú tým, čo
  je, potom čakajú pri tabuli stavby a radnica ukáže presný zoznam. Večer domov, ráno späť. Viac stavieb naraz
  v poradí, ktoré hráč určí ťahaním v zozname.
- **Budovy:** malý dom (4 lôžka), rodinný dom (6), stavebný úrad, prvá skutočná budova skladu, budova radnice
  (otázka 1). Každá v 3 štýloch.
- **Nové bloky (všetky s funkciou):** rysovacia doska (katalóg a zoznam stavieb), tabuľa stavby (postup a chýbajúci
  materiál priamo vo svete), vytyčovací kolík (hranica parcely, dá sa posunúť pred začatím), regál skladu (kapacita,
  ukazuje uložený tovar), skladový pult (vklad a výber z evidencie), domová tabuľka (kto býva, voľné lôžka),
  zrubová stena, hrazdená stena, šindľová strecha so štítom, okenica (otvára sa cez deň), lampáš na konzole.
- **Obrazovky:** Radnica v rámci REALMS (Prehľad, Obyvatelia, Stavby, Sklad), Stavebný úrad (katalóg s obrázkami,
  detail stavby s materiálom, poradie stavieb), Sklad (evidencia, hľadanie, pohyby).
- **Technicky:** sklad sa mení na evidenciu, osada beží aj mimo dosahu, UI rámec do spoločnej knižnice.
- **Riziká:** hľadanie cesty na lešení a v nerovnom teréne; ničenie hráčových blokov (stavba nikdy neprepíše
  blok s inventárom ani blok mimo parcely); duplikácia materiálu pri zrušení a uložení uprostred stavby.
- **Test:** GameTesty (stavba z materiálu, chýbajúci materiál, svah, zrušenie, uloženie uprostred, hráč pomáha,
  stavba počas neprítomnosti hráča), snímky každej budovy zvonka aj zvnútra vo všetkých štýloch, meranie času
  stavby.

### C3 Práca a jedlo
- **Hráč robí:** postaví lesnícky podnik a statok, vymedzí im pozemok (les, polia) ťahaním na mape osady. Určí,
  koľko ľudí kde pracuje, alebo to nechá na automat. V krčme prijíma návštevníkov, ktorí sa chcú usadiť.
- **Hráč vidí:** lesníci sadia, rúbu a vozia kmene; sedliaci orú, sejú, žnú, kŕmia zvieratá; kuchárka varí
  a ľudia na obed prídu k stolu. Večer je v krčme plno. Na poli stojí strašiak a rastú skutočné plodiny.
- **Správanie:** denný režim (§5). Hlad má následky: hladný pracuje na 50 %, po 3 dňoch chce odísť a po varovaní
  odíde. Prácu dostane každý podľa schopností; zručnosť rastie praxou. Príchod: otvorený, regulovaný (hráč schvaľuje
  v krčme), zatvorený.
- **Budovy:** lesnícky podnik s pílou, statok (stodola, maštaľ, kurín), kuchyňa s jedálňou, krčma, studňa.
- **Nové bloky:** klát s pílou (kmeň → dosky), hraničný kameň zóny, sýpka (ukazuje plnosť), kŕmidlo a napájadlo
  (zvieratá bez nich nerastú), strašiak (chráni úrodu), kotol a pec kuchyne (varia zo skladu), jedálenský stôl
  s lavicou (miesto na jedenie), výčap (krčma, nábor), studňa s rumpálom (voda pre kuchyňu a polia).
- **Obrazovky:** Práca v radnici (miesta, kto kde robí, dôvody prestojov), Statok a Les (pozemok, plán, výnos za
  deň), Krčma (návštevníci s menom, remeslom a tým, čo žiadajú).
- **Riziká:** výkon polí a zvierat pri veľkej osade (počíta sa výnos, bloky plodín sa menia len pri hráčovi);
  rovnováha jedla; aby les neničil krajinu mimo zóny.
- **Test:** GameTesty výnosov bez dvojitého výnosu (fyzický blok vs. evidencia), 30 dní simulácie 20 obyvateľov
  bez zásahu, test hladu a odchodu, snímky práce.

### C4 Peniaze v osade – napojenie na Economy (odporúčam presunúť sem, otázka 3)
- **Hráč robí:** otvorí osade účet v banke, určí mzdy podľa práce a nájom za bývanie, predáva prebytky skladu na
  trhovisku. Parcely predá alebo prenajme cez kataster.
- **Hráč vidí:** v deň výplaty ľudia stoja pri pokladni radnice, míňajú na trhovisku a v krčme. V radnici rozpočet:
  príjmy, mzdy, čo zostalo.
- **Prepojenie:** obyvatelia sa stanú domácnosťami Economy (12 skupín sa počíta zo skutočných ľudí namiesto
  odhadu). Pracovisko môže patriť firme z registra. Poisťovňa a realitný fond vidia skutočné domy. Peniaze vedie
  výlučne Economy; Civilization bez Economy platí naturáliami (jedlo, bývanie) ako v C3.
- **Nové bloky:** mestská pokladňa (výplata, dane neskôr), katastrálna kniha (parcely a vlastníci).
- **Riziká:** dve pravdy o peniazoch (rieši sa tým, že Civilization žiadne zostatky nemá); pád, keď Economy chýba.
- **Test:** hra s Economy aj bez nej, mzdy 7 dní bez straty centu, predaj zo skladu bez duplikácie tovaru.

### C5 Remeslá, kuriéri a priority
- **Hráč robí:** stavia remeselnícky dvor (kováč, pekár, kamenár, tesár) a ťažobný podnik. Nastaví priority
  zásobovania (kritická, vysoká, bežná, nízka) klikom, cieľové zásoby a cesty.
- **Hráč vidí:** kuriérov s nošou, neskôr ručné vozíky a povozy na cestách; geológa, ktorý vytyčuje baňu;
  baníkov v skutočnej šachte s dennou hranicou ťažby (žiadne diamanty ani smaragdy).
- **Budovy:** remeselnícky dvor s dielňami, baňa a kameňolom, tržnica, vozáreň. Vylepšenie budov prístavbou.
  Registrácia vlastnej stavby hráča ako budovy podľa vybavenia.
- **Nové bloky:** nákladná rampa (miesto odovzdania zásielok), vozík a povoz, cestný patník (cesta zrýchľuje
  dopravu), vyhňa s mechom, pekárska pec, kamenárska stolica, banský výťah, výstavná tabuľa ložiska.
- **Obrazovky:** Zásobovanie (zásielky na ceste, priority, úzke miesta), Dielňa (čo vyrába, z čoho, pre koho),
  Baňa (ložisko, denná hranica využitá v %).
- **Riziká:** rezervácie materiálu medzi stavbami a výrobou, uviaznuté zásielky, výkon povozov.
- **Test:** celý reťazec strom → dosky → dom bez zásahu hráča, 100 obyvateľov 30 dní, meranie záťaže servera.

### C6 Ľudia a rodiny
- **Hráč robí:** stavia školu, ošetrovňu s kúpeľmi, rozhoduje o dôchodkoch a o tom, koho prijme.
- **Hráč vidí:** svadby, deti, ktoré rastú a chodia do školy, učňov u majstrov, starých ľudí na lavičke, pohreb
  a pamätnú stenu. Spokojnosť v % s tromi najsilnejšími dôvodmi. Pri dlhej nespokojnosti odchody, žobráci
  a počmárané múry, ktoré treba opraviť.
- **Budovy:** škola, univerzitný kampus s knižnicou, ošetrovňa s kúpeľmi, cintorín s kaplnkou, ubytovňa.
- **Riziká:** starnutie a odchod kľúčových ľudí, výkon rodinných väzieb, citlivosť tém (smrť nastaviteľná).
- **Test:** 100 herných dní zrýchlene, demografia bez vymretia a bez výbuchu, snímky životných udalostí.

### C7 Mesto a správa
- **Hráč robí:** na mape mesta kreslí zóny a ulice, nechá si navrhnúť celú štvrť a schváli ju. Rozšíri územie.
  Vymenuje správcov (mesta, skladu, stavieb) a zvolí im voľnosť: radí / koná v rozpočte / koná sám.
- **Hráč vidí:** mesto, ktoré rastie samo podľa plánu; hradby, brány, mosty, dláždené ulice s lampami; stráže.
  Budovy mierne chátrajú a údržbári ich opravujú.
- **Obrazovky:** Mapa mesta (spoločná `TownMap` z Economy, funguje pre stovky domov), Správcovia, Údržba.
- **Riziká:** automatický návrh štvrte v teréne, nechcené rozhodnutia správcu (veľké peniaze vždy schvaľuje hráč).
- **Test:** návrh štvrte na 5 typoch terénu, 300 obyvateľov a 150 domov na jednej mape, správca 30 dní sám.

### C8 Viac sídiel
Dedina, ťažobná osada, vysunutá stanica, obchodná základňa. Spoločný trh práce, sťahovanie rodín medzi sídlami
za lepšou prácou a bývaním, výprava do Netheru a neskôr baňa v ňom. Sídlo mimo hráča beží len v dátach.
Test: 3 sídla, presun rodiny bez duplikátu, 500 obyvateľov spolu.

### C9 Háčiky pre ďalšie mody (priebežne, uzavrie sa tu)
Prístav a lodenica (Maritime), kostol a krypta (Religion), magická fakulta (Magic), úrady, dane a občianstvo
(Governance), druhy a cudzie civilizácie (World). Civilization postaví budovu a dá ľudí; pravidlá dodá daný mod.
Rozhranie `CivilizationApi` rastie s každým míľnikom, iné mody nikdy nečítajú dáta priamo.

## 5. Deň obyvateľa
Svitanie: vstane, raňajky doma. Dopoludnia práca. Poludnie: obed v jedálni alebo doma. Popoludní práca. Podvečer:
trh, studňa, námestie. Večer krčma alebo rodina. Noc: spánok vo vlastnej posteli. Dážď: pod strechu. Nebezpečenstvo
v noci: domov a zavrie dvere. Pri stretnutí pozdraví hráča menom; po kliknutí povie, čo robí a čo mu chýba,
a otvorí svoju kartu (práca, domov, rodina, spokojnosť, zručnosti).

## 6. Obrazovky podľa miesta (rám sa líši, rozloženie je spoločné)
Radnica: úradná kniha s pečaťou osady. Stavebný úrad: rysovacia doska s modrým výkresom. Sklad: debnenie
a kriedová tabuľa. Krčma: sud a drevená tabuľa s lístkami. Statok a les: zelený hospodársky zápisník. Baňa:
kamenný rám s banským kladivom. Karta obyvateľa: list s portrétom. Voľby sú vždy viditeľné a klikateľné.

## 7. Vo veľkom
Cieľ: 1000 obyvateľov v jednom meste na MacBooku Air M4 plynulo (§0).
Telá len pri hráčovi. Zoznamy so stránkami, hľadaním a filtrom. Mapa so zhlukmi. Každý míľnik má záťažový test
s číslom, ktoré sa zapíše do `docs/dev/stav.md`.

## 8. Korupcia a podvody
- Správca skladu môže „stratiť“ tovar: v evidencii ostane stopa (manko pri inventúre).
- Staviteľská firma môže naúčtovať viac materiálu, než stavba spotrebovala: porovnanie s predlohou to ukáže.
- Práca načierno bez zmluvy: lacnejšia, bez poistenia, pri kontrole pokuta (pravidlá dodá Governance).
- Pridelenie parcely známemu pod cenu, úplatok správcovi za prednosť v poradí stavieb.
- Falošní obyvatelia na výplatnej listine („mŕtve duše“).
Hráč to môže robiť aj odhaľovať. Stopy číta audítor a noviny z Economy.

## 9. Zásadné otázky (odporúčanie je vždy A)
1. **Radnica.** A: osada sa založí zakladacím stolom v stane, staviteľ potom postaví skutočnú budovu radnice
   (3 štýly) a úrad sa presťahuje dnu. B: radnica ostane jeden blok.
2. **Sklad.** A: jedna evidencia osady, tovar je vidieť na regáloch, vkladá sa cez pult. B: skutočné truhlice,
   z ktorých si berie každý (jednoduchšie, ale pri stovkách ľudí pomalé a neprehľadné).
3. **Peniaze skôr.** A: napojenie na Economy hneď po práci a jedle (tu C4), lebo Economy je hotová a chýbajú jej
   skutoční ľudia. B: až po remeslách a kuriéroch, ako bolo pôvodne.
4. **Nebezpečenstvo.** A: obyvateľov moby zrania (liečia sa doma, nepracujú), smrť len vekom, chorobou a hladom
   od C6, dá sa vypnúť. B: nezraniteľní navždy. C: môžu zomrieť hneď od C2.
5. **Mesto v Economy.** A: po napojení sa dnešné abstraktné mesto Economy stane hráčovou osadou; kým má málo ľudí,
   zvyšok dopytu tvorí „okolie“. B: hráčova osada bude nové mesto vedľa dnešného.
6. **Tempo stavby.** A: malý dom postaví 1 staviteľ za 1 herný deň (20 min), traja 3× rýchlejšie; veľké stavby
   hodiny. B: dvakrát rýchlejšie. C: dvakrát pomalšie.

## 10. Predpoklady, ktoré som rozhodol sám
3 štýly stavieb od C2. Staviteľ stavia aj bez hráča. Hráč môže stavať s čatou. Vlastná stavba hráča sa dá
registrovať od C5. Diamanty a smaragdy sa nikdy neťažia automaticky. Mená a vzhľad obyvateľov ostávajú z C1,
pribudnú deti a starci. Fantasy druhy až vo World. Každý míľnik = jedno PR s jedným náhľadom na konci.
