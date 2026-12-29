# Kult Siedmich v hre, 1. až 3. časť (25. 12. 2026)

Mod `realms_religion` (`religion/`, balík `sk.realms.religion`, závisí od Economy a Elite). Koncept a rozhodnutia zakladateľa: `04-kult-siedmich.md`.

## Dohodnuté
- 07:49 zakladateľ schválil koncept a zadal programovanie.
- 07:54 noviny Elity a kult majú **silný prienik**.
- Z `04`: úrovne bez náhody, nenávratné dotácie, kult nikdy nie je v strate, peniaze vidno na stavbách a ľuďoch, pápež je dokonalý a zrodený z podstaty boha (08:34). Podoby: pápež Kŕdeľ s rozpadnutou mitrou, biely kňaz s polmaskou, fanatik s maskou mory, veriaci v kapucni.

## Čo je v hre (čísla sú návrh Claude)
- Kult má len **zakladateľ Elity**. Nechá zrodiť pápeža, osadí Pečať krypty na zem a krypta sa postaví sama.
- **1. úroveň, Pivnica:** pápež a jeden veriaci, jeden pripravovaný človek, jeden príkaz naraz.
- **2. úroveň, Sieň mory:** stojí vyššiu zo súm 5 000 € a 5 % majetku. Treba hotovú kryptu a jedného vzatého človeka. Pribudne kňaz (príprava o 30 % kratšia), dvaja fanatici, traja veriaci, dvaja pripravovaní a dva príkazy naraz. Chatrč dostane komín, drevo a svetlo.
- **Dar** 500 € alebo 1 000 €. Po 28 dňoch bez daru klesá vplyv každý týždeň o 10 % (najmenej na 50 %), jeden človek stíchne a svietniky zhasínajú. Dlh nevzniká.
- **Príkaz** 500 €: Získať, Upokojiť, Rozhnevať, Vypátrať. Výsledok je istý, mení sa len čas. Vykoná ho človek pod pápežom (najprv fanatik, potom veriaci, kňaz posledný) a kým je na ceste, v krypte nie je. Bez ľudí práca stojí.
- **Pripravený človek:** 2 až 21 dní podľa sily pocitu. Vziať si ho dá len v krypte. Vyslaný prenesie 60 % svojho pocitu na najviac 40 ľudí na 7 dní, potom má 28 dní pokoj.
- **Obrad** raz za 7 dní v noci v krypte: vplyv +15 % a dary 10 € od člena.
- **Voľnosť pápeža:** Pýta sa, Vyberá, Koná.
- Sumy sa násobia cenovou hladinou. Dotácie dostanú domácnosti NPC, peniaze nemiznú.
- Keď vstúpi zakladateľ, ľudia kľaknú a kŕdeľ okolo pápeža sa zdvihne.

## 2. časť: kult ožije (čísla a podrobnosti sú návrh Claude)
- **Zrod pápeža:** má vlastné ID, nie je v `Folk`, nestarne a nezomiera. Telo dostane, keď boh prvý raz vojde do krypty. Svet s vybraným ľudským pápežom sa prevedie sám a človek je voľný.
- **Trón** v sieni za oltárom: kým na ňom boh sedí, všetci kľačia. Pravý klik z neho prenesie do chatrče (tajný východ).
- **Pápež osloví** boha pri príchode najviac tromi vetami. **Hlas krypty:** šepot, spev, zvon a krídla, vlastné vypočítané zvuky.
- **Znak mory** pred dverami vyhliadnutého človeka v osade: jeden za noc, najviac tri, zmizne po 3 dňoch, najviac 12 susedov dostane strach 30 % na 3 dni. Treba načítaný svet a dvere do 9 blokov.
- **Nočný sprievod** raz za 7 dní, keď je hráč do 48 blokov a obrad je dostupný.
- **Dar od ľudí** raz za 7 dní v truhličke v krypte. Štyri dary zdravého kultu zaplatia presne jednu dotáciu na udržanie (125 € alebo 250 € týždenne), slabší vplyv a stíchnutí ľudia ho zmenšia. Platia ho domácnosti mesta, nikto nedá viac než 10 % úspor. Nevyzdvihnuté dary sa nehromadia. **Postup na vyššiu úroveň ide vždy z vrecka boha**, aby dotácie ďalej boleli.
- **Listy po more:** týždenná správa, dozretý človek a nový dar prídu naraz, najviac jedna mora za deň. Klik na ňu otvorí okno kultu.
- **Tajný pozdrav:** ľudia kultu sa uklonia, keď boh prejde do 4,5 bloku, znova až po vzdialení.
- **Stena vyvolených** pri vchode do siene: sviečka vo farbe emócie a meno, horí 28 dní, najviac šesť, najnovšie ostávajú. Výklad slova „dočasne“: zhasína sviečka, nie celá stena.
- Staršej krypte sa trón a stena doplnia samy (`CryptPlan.VERSION`), na bloky hráča s obsahom sa nesiahne.

## 3. časť: jednohubky a 3. úroveň (čísla a podrobnosti sú návrh Claude)
- **Zbierka, spoveď, mora na okne vyhliadnutého a úkryt:** štyri drobnosti schválené 09:06. V úkryte sa krypta pred cudzím hráčom vyprázdni.
- **3. úroveň, Sieť:** stojí vyššiu zo súm 20 000 € a 8 % majetku a treba na ňu troch vzatých ľudí. Kult má najviac 20 ľudí, štyri miesta v celách a dar 2 000 €.
- **Biskup** vznikne z najdlhšie slúžiaceho kňaza. Tretí príkaz naraz platí, až keď má v meste sídlo.
- **Krycí obchod so sviečkami** postaví Pečať osadená aspoň 40 blokov od krypty. Vpredu je predavač a tovar, vzadu za závesom pracovňa biskupa. Pred cudzím hráčom biskup zmizne.
- **Archív tajomstiev** je nová sála krypty a záložka okna. Vypátraný človek v ňom ostane (najviac 48) a ďalší príkaz naňho trvá polovicu času. Každé tri tajomstvá rozsvietia jednu skriňu z deviatich.

## 4. časť: kardinál a arcikardinál (čísla a podrobnosti sú návrh Claude)
- **4. úroveň, Ruka:** stojí vyššiu zo súm 60 000 € a 12 % majetku a treba na ňu šiestich vzatých ľudí. Kult má najviac 24 ľudí, päť pripravovaných, štyri príkazy naraz a dar 4 000 €.
- **Kardinál** povýši z biskupa a má v krypte kabinet so štyrmi znakmi. Drží jednu moc, zmení ju najviac raz za 7 dní (klik na znak alebo okno Ľudia):
  - Peniaze: týždenný dar aj zbierka o polovicu väčšie.
  - Politika: príkazy na ľudí s vplyvom aspoň 50 % trvajú polovicu.
  - Zákon: kult bez daru začne tíchnuť o 14 dní neskôr.
  - Noviny: EliNews pomáhajú príprave dvojnásobne.
- **5. úroveň, Tieň:** stojí vyššiu zo súm 150 000 € a 16 % majetku a treba na ňu desiatich vzatých ľudí. Kult má najviac 28 ľudí, šesť pripravovaných, päť príkazov naraz a dar 8 000 €.
- **Arcikardinál** povýši z kardinála a sedí v sieni zasadnutí za kabinetom. Každý príkaz okrem Vypátrať zasiahne aj najviac 12 ľudí, ktorí s cieľom žijú alebo pracujú; členov Elity a kultu vynechá.
- Uvoľnené miesto obsadí vždy najdlhšie slúžiaci z nižšej hodnosti. Koncept má sedem úrovní, v hre je päť; posledné dve (`04`) čakajú na ostatných bohov.

## Kult Nekromanta (25. 12.)
**Dohodnuté:** hierarchia je tá istá ako u zakladateľa, mení sa vzhľad a práca. Pápež je Kostený pápež, arcikardinál Maršal mŕtvych, kardinál Hrobár. Farba karmínová, zelená nikdy.

**Návrh Claude (čaká na názor zakladateľa):**
- Kult hľadá smútiacich, vystrašených a ľudí od 45 rokov. Pripravený človek zasvätí Nekromantovi dušu a žije ďalej; Nekromant dostane hneď 6 až 10 duší.
- Po smrti zasväteného príde jeho duša do klietky v Podsvetí. Pri plných klietkach príde ako obyčajné duše (`Necro.RARE_WORTH`). Z obyvateľa nikdy nevznikne vojak.
- Vyslaný zasvätený utešuje ľudí okolo seba: týždeň sa neboja a za každých štyroch príde jedna duša, najviac 10. Pocity nevkladá, tie patria zakladateľovi.
- Namiesto Rozhnevať má príkaz Pohreb: 8 duší, s Maršalom aj po jednej za každého z 12 ľudí okolo.
- Krypta je kostnica (stĺpy z kosti, lebky v stenách, trón z rebier, kosy na stene), pri chatrči sú hroby, krycí obchod je pohrebníctvo, listy nosí havran.
- Ceny, úrovne a limity sú rovnaké ako u zakladateľa. EliNews ovláda len zakladateľ.
- Skúšanie: kláves N, Nekromant, potom okno Kult. Vtedy platia príkazy len pre jeho kult, zakladateľov beží ďalej sám. Členovia Elity sa v cudzej krypte nerátajú ako cudzí.

## Kult Sudcu (25. 12.)
**Dohodnuté:** rovnaká hierarchia, prisahá sa len z vlastnej vôle, Sudca z prísah nemá peňažnú výhodu.

**Návrh Claude (čaká na názor zakladateľa):**
- Ľudia: Zapečatený pápež, Žalobca, Notár. Farby čierna, zlatá a slonovina.
- Kult hľadá ukrivdených (krivda, pomsta, hnev), inak ľudí čestnej povahy. Pripravený človek prisahá, krivda ho pustí a je prisažným svedkom, kým žije. Ovládnutý alebo zastrašený prisahať nemôže.
- Keď niekto dostane Sudcov znak za porušenie prísahy, svedkovia a ich okolie to vedia a menej mu dôverujú (`EliteApi.addMarked`, `world/Oaths`).
- Vyslaný svedok svedčí ľuďom okolo seba: pustia krivdu a viac veria Sudcovi.
- Namiesto Rozhnevať má príkaz Zmierenie: cieľ prisahá na 28 dní mier tomu, s kým má najväčší spor. Prísaha je zapísaná v Sudcovej knihe a platí v jej limite. So Žalobcom sa upokojí aj 12 ľudí okolo.
- Krypta je súdna sieň (trón medzi váhami, za ním obrí zvitok zákona), krycí obchod notárska kancelária, listy nosí sova.
- Ceny, úrovne a limity sú rovnaké ako u zakladateľa.

## Kult Dimenzionistu (25. 12.)
**Dohodnuté:** rovnaká hierarchia, mení sa vzhľad a práca.

**Návrh Claude (čaká na názor zakladateľa):**
- Ľudia: Pápež Brán, Kartograf, Mýtnik. Farby hviezdna modrá a strieborná.
- Kult hľadá nespokojných (frustrácia, závisť, ctižiadosť), inak ľudí odvážnej povahy. Pripravený človek je strážcom brány, kým žije.
- Každí dvaja strážcovia pridajú sieti brán jeden bod sily, najviac päť (10 až 15). Hlásia aj to, kto cudzí prešiel bránou (`EliteApi.guards`, `EliteApi.addCrossed`, `world/Roads`).
- Vyslaný strážca zmapuje okolie: do archívu pribudne najviac päť tajomstiev.
- Namiesto Rozhnevať má príkaz Odlúčiť: cieľ a jeho najbližší si prestanú veriť. S Kartografom ochladne aj 12 ľudí okolo. Pocity nevkladá, tie patria zakladateľovi.
- Krypta je hvezdáreň (trón v roztvorenej bráne, hviezdy zo stropu, ľadové stĺpy), krycí obchod predáva mapy, listy nosí lastovička.
- Ceny, úrovne a limity sú rovnaké ako u zakladateľa.

## Kult Prízraka (25. 12.)
**Dohodnuté:** pápež Bez tváre s piatimi maskami (pokoj, hnev, smútok, strach, závisť), biela a strieborná; rovnaká hierarchia, mení sa vzhľad a práca.

**Návrh Claude (čaká na názor zakladateľa):**
- Ľudia: Režisér (arcikardinál), Dvojník (kardinál). Okolo pápeža krúži päť masiek.
- Kult hľadá závistlivých a vystrašených, inak ľudí, ktorí radi klamú. Pripravený človek je herec: požičia Prízrakovi svoju tvár a hrá preňho, kým žije.
- Keď Prízrakovi niekto strhne tvár, každý herec skráti čakanie na ďalšiu o 10 sekúnd (60 až 10) a kult to nahlási (`EliteApi.lend`, `actors`, `addTorn`, `world/Stage`).
- Vyslaný herec: ľudia okolo zabudnú, čo zlé vedia o vymyslených postavách Prízraka.
- Namiesto Rozhnevať má príkaz Škandál: šesť ľudí okolo cieľa (s Režisérom o 12 viac) mu prestane veriť a vina postáv Prízraka padne naňho. Pocity nevkladá, tie patria zakladateľovi.
- Krypta je divadlo (obrovská maska za zrkadlovým trónom, opony, šachovnica, bábkové javisko), krycí obchod je maskéreň, listy nosí straka.
- Ceny, úrovne a limity sú rovnaké ako u zakladateľa.

## Ako pridať ďalšieho boha
1. Riadok v `core/God` (pozícia, prípona, štyri príkazy).
2. Ľudia v `concept.cjs` (`PEOPLE`, `HELD`), zariadenie v `furniture.mjs` s vlastnou paletou a kusmi (vzory `bone.mjs`, `law.mjs`, `sky.mjs`, `mask.mjs`; bielej pod lampášmi navyše treba vlastný jas, inak zhnedne, vzor `God.PHANTOM` v `CultistRenderer` a `FurnitureRenderer`; striebro a modrú pod teplými lampášmi treba v `install.py` ochladiť, inak vyjdú béžové; pri žiarivej zlatej zapnúť v `bake` voľbu `keep`, inak svetlo prejde do zelenej).
3. Materiály stavby v `crypt/Style`, farba okna v `CultScreen.SKINS`, pečať v `CultContent.SEALS`.
4. Vlastné vety s príponou v jazykových súboroch (`core/Words` ich použije, ak existujú).
5. Výber ľudí v `world/People.pick` a účinok v `CultService` (claim, send, finish).

## Zakladateľ: nový vzhľad a úrad (25. 12., podľa schváleného konceptu)
- Štóly s pierkami, páv v kráľovskej modrej len na pierkach, všetko kovanie zlaté, arcikardinál s vejárom, biskup s mitrou z pierok a bez palice.
- 1. úroveň stojí 2 000 € a je hneď luxusná: kamenný palácik, zlatý salón, pápežov úrad (mapa ľudí, listy, vejár). V sieni je úrad pri vchode.
- Kláves K: zavolať a poveriť ktoréhokoľvek člena na diaľku.
- Ľudia v krypte nestoja: kňaz chodí k úradu, fanatici na obchôdzku, veriaci k oltáru a daru.
- Veriaci a fanatici cez deň chodia po meste (stred osady, budovy podnikov, Centrálna banka, krycí obchod) ako obyčajní ľudia s malou morou na hrudi; dá sa s nimi hovoriť ako s každým. V noci a keď je boh v krypte, v meste nie sú (`world/TownLife`).
- V pokoji má každá hodnosť vlastné gesto a každý človek svoj čas, fanatici sa obzerajú (`tools/art/motion/kult.py`).
- Pivnica má stoličky, kotol, slamené lôžka, sudy, police a visiace lampáše, cely majú stoličky (`crypt/CryptPlan`).
- **Nie je v kóde:** vlastný dom a práca každého veriaceho, kňazi mimo krypty a obchodu, príkaz celej hodnosti naraz.

## Prienik s EliNews
- Pápež dá novinám napísať pocitom (`EliteApi.ink`), okno číta zvolený pocit priamo z Elity.
- Čitatelia, na ktorých číslo zapôsobilo (`EliteApi.addPrinted`), sú medzi návrhmi na prípravu prví.
- Tajná strana novín má tri riadky o kulte (`EliteApi.addPage`).

## Kód
- `core/Cult` pravidlá bez hry, `core/CultData` uloženie, `world/CultService` všetky zmeny (server), `world/People` výber ľudí.
- `crypt/CryptPlan` stavba ako zoznam blokov, `crypt/Crypt` stavba po ôsmich blokoch za tik.
- `content/Cultist` je len podoba, neukladá sa; pravdu má `Cult`.
- Zariadenie: `tools/art/religion/furniture.mjs`, potom `install.py`.
- Ľudia (26. 12., zakladateľ: „aby si prerobil tie náročné modely ako máš napr. tých mobov v krypte“): predloha `art/religion/koncept/postavy.html` sa už neštiepi na kocky. `mesh.cjs` vezme jej hladké plochy, zapečie tiene a rozdelí ich na kosti, `mesh.py` ich vloží do modu, `tools/art/motion/kult.py` napíše pohyby (stoj, gesto, chod, klak, uklon, zrod), `portrait.cjs` podobenky do okna. V hre ich hýbe GeckoLib cez `elite/client/mesh` (`MeshModel`, `MeshBone`): lakte, zápästia, kolená, a rúcho s plášťom sa ohýbajú plynule. Z tváre netrčí nos.
- Poradie po zmene postavy: `mesh.cjs`, `mesh.py`, `kult.py`, `portrait.cjs`. Zhodu stráži `PeopleModelTest`, snímky a videá `REVIEW_SCENE=postavy` (alebo `postavy_0` až `postavy_4`).
- `world/CryptLife` telá, zrod, hlasy, dar a sprievod; `world/DoorMarks` znaky; `world/Mail` a `content/Courier` listy; `crypt/Wall` stena vyvolených a svetlo archívu; `crypt/ShopPlan`, `crypt/Shop` a `world/ShopLife` krycí obchod. Zvuky: `tools/art/religion/sounds.py`.
- Snímky: `tools/review/capture.sh religion sk_sk`, Nekromant s `REVIEW_SCENE=nekromant`, Sudca s `REVIEW_SCENE=sudca`, Dimenzionista s `REVIEW_SCENE=dimenzionista`, Prízrak s `REVIEW_SCENE=prizrak` (spoločná metóda `ReviewCapture.cult`). Testy: `:religion:test`, `:religion:runGameTestServer`.

## Čo chýba
- Kulty ostatných dvoch bohov (Architekt mysle, Vládca svorky) (podoby sú schválené alebo navrhnuté v `04`).
- Pápeži žijúci mimo krypty (zakladateľ to rieši neskôr).
- 6. a 7. úroveň z konceptu. Kardinál je v hre jeden, nie štyria.
- Moci ostatných členov nad pripraveným človekom. Teraz ho vie použiť len zakladateľ.
- Grécka viera (katolícka cirkev je v `06-katolicka-cirkev.md`).
- Neoverené: ako znejú zvuky (kontrolované len spektrogramom), hranie rukou, viac hráčov, Mac, krypta v kopcoch a pri vode.
