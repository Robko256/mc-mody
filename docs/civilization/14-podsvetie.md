# Civilization – podsvetie (nevestince, alkohol, látky, tajomstvá)

23. 12. 2026. **Koncept, žiadny kód.** Smer a otázky (§13) schválil zakladateľ; čísla a podrobnosti sú **návrh** a ladia sa po hraní.
Dopĺňa koncept celého modu (`13-koncept-celeho-modu.md`, PR 13) a drží sa princípu [podvody a ich odhalenie](../02-podvody-a-odhalenie.md).
Vizuálny náhľad: artefakt „Podsvetie REALMS“.

## 0. Dohodnuté so zakladateľom (23. 12. 2026)
- Podsvetie je **priamo v Civilization**, nie samostatný doplnok.
- Podnik je **nevestinec**, nie nočný klub. Pracujú v ňom tanečnice a tanečníci, tancuje sa, rozpráva a obchoduje s informáciami.
- **Sex ani nahota v hre nie sú.**
- Patria sem aj alkohol a drogy, aby hra viac vtiahla.
- **Vzhľad: len kamenný palác** s pivnicou. V pivnici sa dejú korupčné udalosti. Hrazdený dom a pivnica pod krčmou vypadli.
- **Zamestnanci sú nútení**: hra má ukázať, aký krutý vie svet byť.
- **Tanec s poriadnymi animáciami** cez existujúci animačný mod, nie strnulé pohyby.
- Odpovede na otázky: **1A 2A 3A 4C 5A** (§13).
- Mod sa verejne vydať neplánuje. Ak sa to zmení, obsah sa upraví.

## 1. Podsvetie jednou vetou
Nevestinec zarába na pití a zábave, ale jeho skutočný tovar sú tajomstvá: kto ich má, má v hrsti mesto, kým niekto nemá v hrsti jeho.

## 2. Pevné hranice (predpoklady, zapracované do pravidiel hry)
1. **Len dospelí.** Zamestnať, obslúžiť aj pustiť dnu sa dá iba obyvateľ v dospelom veku. Kontroluje to server nad záznamom obyvateľa, nie obrazovka. Dieťa sa v dome nikdy neobjaví.
2. **Sex sa neukazuje, nepredáva ani nenaznačuje.** V ponuke je vstup, nápoj, tanec, stôl a rozhovor v salóniku. Postavy sú oblečené.
3. **Nútenie je dlh, nie sex a nie mučenie.** Ľudí drží v dome dlžná zmluva (§3a). Nútení sú tancovať, obsluhovať a donášať reči. Hra ukazuje, čo to s nimi robí, a nedáva hráčovi žiadne tlačidlo na únos ani bitie.
4. **Látky sú vymyslené**, bez skutočných názvov, zloženia a postupov.
5. **Tajomstvá sú len herné fakty** (dlhy, firmy, úplatky v hre). Hra nikdy nečíta čet, súkromné správy ani inventár skutočného hráča.
6. **Podsvetie neničí stavby** a neberie nič, čo s prípadom nesúvisí. Zhabať sa dá len zakázaný tovar a dôkazy.
7. V nastavení sveta je prepínač: plné / bez látok / vypnuté. Ostatné časti modu od podsvetia nezávisia, takže prípadná úprava pred zverejnením je lacná.

## 3. Nevestinec ako podnik
**Hráč môže byť:** majiteľ, hosť, starosta, ktorý ho povolí alebo stíha, alebo ten, koho v ňom vydierajú. Domy majú aj NPC.

**Kamenný palác** v troch úrovniach na tej istej parcele: prízemie s pódiom → poschodie s galériou a lóžami → celý palác s dvorom. Pivnica je od prvej úrovne. Chodia sem magnáti a radcovia, preto sú tajomstvá silné; je drahý a všetkým na očiach.

**Miestnosti:** vstup, sála s pódiom, výčap, lóže, salónik, šatňa a izby zamestnancov, kancelária. Pod zemou vínna pivnica, tajný salón, skrýša so sušiarňou a zadný východ.

**Bloky s funkciou:**
| Blok | Čo robí |
|---|---|
| Červený lampáš | svieti = otvorené; bez neho hostia neprídu; pri nebezpečenstve ho správca zhasne |
| Pódium | miesto pre tanečníka, jeho zručnosť dvíha náladu sály |
| Výčap | predáva nápoje zo skladu, meria spotrebu suda |
| Lóža so závesom | zatiahnutý záves = nikto nepočuje; odtiahnutý = počuje celá sála |
| Kniha hostí | kto prišiel, s kým sedel, čo dlhuje; pri razii je to dôkaz |
| Načúvacia rúrka | prenáša reč z lóže do kancelárie; kto ju nájde, prestane domu veriť |
| Skrinka tajomstiev | uložené tajomstvá; dá sa vykradnúť aj zhabať |
| Falošná stena | skrýša na tovar, pri razii má šancu obstáť |
| Kvasný sud, pálenica | výroba alkoholu, dozrievanie |
| Sušiaci rám | spracovanie bylín na látky |
| Okrúhly stôl v tajnom salóne | miesto korupčných udalostí; pri stole sa podpisuje, platí a licituje |
| Truhlica zmlúv | dlžné zmluvy ľudí domu; kto ju má, drží ich, a kto ju spáli, oslobodí ich |

**Ľudia:** tanečnica/tanečník, spoločníčka/spoločník (rozpráva sa s hosťami, zbiera reči), výčapník, hudobník, vyhadzovač, správca. Každý má zručnosti **tanec, výrečnosť, mlčanlivosť, vernosť**. Kto je v dome z donútenia, mlčí zo strachu, nie z vernosti, a raz prehovorí.

### 3a. Nútení ľudia
- **Ako sa tam dostanú.** Dospelý, ktorý nezvládol dlh (nebankovka, výpalné, závislosť), podpíše dlžnú zmluvu. Zmluvu väčšinou drží niekto z podsvetia a dom si ju odkúpi. Kto kúpi palác, zdedí aj jeho ľudí.
- **Prečo neodídu.** Dom im k dlhu pripočítava izbu a stravu, takže dlh sotva klesá. Pri dverách stojí vyhadzovač.
- **Čo hráč vidí.** Na pódiu úsmev, v šatni nie. Unavené postavy, tiché odpovede, listy od rodiny, ktorá ich hľadá. Každý má kartu s menom, minulým povolaním a príbehom dlhu zo skutočných udalostí hry.
- **Majiteľ si vyberá:** nechať dlh rásť, zmraziť ho, vyplácať mzdu a pustiť po splatení, alebo zmluvu spáliť. Oslobodený človek môže ostať na riadnu zmluvu.
- **Zvonka sa dá:** vykúpiť človeka, vyviesť ho zadným východom, ukradnúť truhlicu zmlúv, alebo dostať dom pred súd.
- **Cena útlaku.** Nútený dom je zo začiatku lacnejší. Strach však kazí tanec aj náladu, ľudia utekajú, ochorejú alebo začnú piť, rodiny idú za strážou a každý z nich je **najsilnejší svedok proti majiteľovi**. Riadne platený dom má na začiatku vyššie náklady, dlhodobo zarobí viac.

### 3b. Udalosti v pivnici
Raz za niekoľko dní sa v tajnom salóne niekto stretne. Vznikne to len vtedy, keď na to v hre je skutočný dôvod.
| Udalosť | Kto príde | Hráč môže |
|---|---|---|
| Úplatok za stavbu | radca a staviteľ | sprostredkovať za podiel, zapísať, prekaziť |
| Dražba tajomstva | magnáti, Tichá Magda | predať, dražiť, podstrčiť klebetu |
| Dohoda o cene | dvaja konkurenti z trhu | pridať sa, udať, nakúpiť vopred |
| Druhá kniha | správca a účtovník | prať peniaze, vyrovnať, spáliť |
| Odkúpenie zmlúv | bratia Kolárovci | kúpiť dlh a človeka pustiť, odmietnuť, svedčiť |
| Rokovanie gangov | vodcovia | sprostredkovať mier, postaviť sa na stranu, zavolať stráž |
Kto sedí pri stole, je zároveň svedok. Každá udalosť vytvorí tajomstvo aj o hráčovi.

### 3c. Tanec a animácie
Overené na Modrinthe 23. 12. 2026 pre NeoForge 26.1.2:
| Mod | Verzia | Licencia | Verdikt |
|---|---|---|---|
| **GeckoLib** | 5.5.3, stabilná | MIT | **odporúčané** pre postavy domu a neskôr všetkých obyvateľov |
| AzureLib | 4.1.6, stabilná | MIT | záloha, podobné možnosti |
| Player Animation Library | 1.3.1, beta | MIT | len ak má tancovať aj hráč |
| Emotecraft | 3.6.0, beta | GPL-3.0 | nepoužiť: hotový mod na gestá hráčov, prísnejšia licencia |

GeckoLib je knižnica na prehrávanie animácií, **hotové tance neobsahuje**. Tance sa urobia vlastné: postava s ohybným lakťom, kolenom, pásom a krkom, látka a vlasy s oneskorením. Prvá sada: 4 sólové tance, 2 párové, prechody medzi nimi, únava, úklon, hudobníci a 6 reakcií publika. Tempo podľa hudby, každý tanečník začína inde, aby sa nehýbali naraz. Animujú sa len postavy v dohľade. Vzhľad pohybu schváli zakladateľ na videu z hry, nie na obrázku. Ďalšia závislosť znamená druhý súbor v priečinku `mods`; pred použitím sa pripne presná verzia a overí v builde.

**Večer v dome:** lampáš sa zažne → hostia prídu podľa povesti, ceny a nálady (rovnaký výber ako pri predajniach Economy) → pije sa, tancuje, hrá hudba → jazyky sa rozviažu → pred ránom správca zapíše tržbu a reči. Kým je hráč preč, večer sa vypočíta v dennej dávke. Pri vypnutej hre nič.

## 4. Peniaze
- Nový typ firmy v registri Economy: **Nevestinec** (živnosť až a.s.). Všetky peniaze sú v účtovnej knihe Economy.
- **Cieľové zloženie príjmu dobre vedeného domu** (návrh na ladenie): nápoje 45 %, vstup a lóže 25 %, tanec 10 %, informácie 20 %. Sumy v € až po prepočte čísel Economy.
- **Náklady:** mzdy alebo splácanie odkúpených dlhov, nápoje, hudba, ochranka, nájom, daň, prípadne výpalné.
- **Pitie na dlh:** hosť môže piť na sekeru. Dlh sa vymáha, predá nebankovke, alebo odpustí za reči.
- **Druhá kasa:** majiteľ môže časť tržby zatajiť. Stopa vzniká sama: výčap vytočil viac, než kniha predala.
- **Pranie:** dom môže vykázať hostí, ktorí neprišli. Stopa: viac hostí, než je v dome miest.
- Obe veci číta **audítor** z Economy. Na pranie nestačí kliknúť raz: stopy sa sčítavajú a nemiznú.

## 5. Tajomstvá – hlavná mechanika
**Tajomstvo je záznam:** o kom, čo, z čoho vzniklo, deň, sila, kto o ňom vie. Vzniká **len zo skutočnej udalosti v hre** (dlh, plánovaný nákup akcií, skrášlený výkaz, úplatok, hroziaci krach). Zo zúčastnených ho niekto musí poznať a prísť do domu.

| Stupeň | Ako vznikne | Na čo stačí |
|---|---|---|
| Klebeta | povedal ju jeden opitý hosť, môže byť skreslená | vlastný úsudok, noviny ako komentár |
| Overená vec | potvrdil ju druhý, nezávislý zdroj | predaj, nátlak |
| Dôkaz | listina, kniha dlhov, svedok | súd, audítor, istý nátlak |

Hra neukáže percento pravdivosti, len zdroj: kto to povedal, v akom stave a či to má dôvod.

**Čo s tajomstvom:**
| Voľba | Zisk | Cena |
|---|---|---|
| Využiť | nakúpiť či predať skôr než ostatní | obchod tesne pred správou je stopa |
| Predať | peniaze od magnáta, konkurenta, novín | kupec vie, že ho máš; hodnota klesá s každým, kto to vie |
| Vydierať | peniaze, zákazka, hlas, prižmúrené oko | obeť sa bráni, viď nižšie |
| Odovzdať | povesť, pokoj od strážnikov, odmena | hostia si zapamätajú, že dom hovorí |
| Spáliť | dlžník ti ostane zaviazaný | tajomstvo je preč |

**Vydieranie nesmie byť tlačidlo na peniaze.** Obeť reaguje podľa povahy, sily tajomstva a výšky žiadosti: zaplatí, zjednáva, prizná sa verejne (tajomstvo stratí cenu), udá ťa, alebo si začne hľadať niečo na teba. Každá ďalšia žiadosť voči tej istej obeti šancu na odpor zvyšuje a pridáva stopu.

**Platí to aj naopak.** Dlhy, návštevy a podvody hráča môžu skončiť v cudzej skrinke. Príde list s ponukou: zaplatiť, priznať sa, alebo zistiť, kto hovoril.

**Pitie s informátorom:** spoločný pohár mu rozviaže jazyk, ale rovnako hovorí aj hráč. Čím viac vypije, tým väčšie tajomstvo o sebe vyzradí.

## 6. Alkohol
| Nápoj | Z čoho | V hre |
|---|---|---|
| Pivo | obilie | lacné, nálada v krčme, pracovníci spokojnejší |
| Víno | vinič (nová plodina) | zreje v sude, starší ročník má vyššiu cenu |
| Pálenka | ovocie a zemiaky | silná, zohreje v zime, rýchlo rozviaže jazyk |

Podnapitosť 0–100 %: do 30 % dobrá nálada a odvaha, od 60 % tackanie a prezrádzanie, pri 100 % hráč zaspí a zobudí sa ráno pri dome, okradnutý najviac o hotovosť vo vrecku (nikdy o predmety). Kývanie obrazu sa dá vypnúť. Alkohol je bežný tovar Economy s kvalitou a cenou.

## 7. Látky (vymyslené)
| Látka | Pôvod | Čo dá | Čo zoberie |
|---|---|---|---|
| **Hmlovka** | lístie z močiara | pokoj, žiadny strach, rýchlejšie hojenie | spomalí, na druhý deň sa nechce pracovať |
| **Iskrík** | kryštalický prach z jaskynných húb | rýchlejšia práca a ťažba | po odznení hlad a slabosť |
| **Čierny med** | med nočných včiel | necíti ranu, výdrž | najsilnejší návyk, najhorší dojazd |

Každá dávka má tri časti: **účinok → dojazd → chuť na ďalšiu**. Opakovaním sa účinok skracuje a dojazd predlžuje, takže dlhodobo sa neoplatí nikomu okrem predavača.
Cesta tovaru: zber alebo skrytý záhon → sušiaci rám → priekupník alebo dom. Zákaz dvíha cenu aj riziko, povolenie prináša daň a viac závislých na očiach.

## 8. Následky
**Návyk 0–100 %** má každý obyvateľ aj hráč. Počíta sa raz za deň.
| Návyk | Obyvateľ | Hráč |
|---|---|---|
| do 30 % | občas míňa viac | nič |
| 30–60 % | vynecháva prácu, míňa úspory | bez dávky pomalšia ťažba |
| 60–85 % | dlhy, nebankovka, hádky doma | slabosť a hlad, kým si nedá alebo neprečká |
| nad 85 % | stratí prácu, kradne zo skladu, hrozí strecha nad hlavou | to isté silnejšie, NPC s ním nechcú obchodovať |

**Cesta von:** ošetrovňa (3 dni liečby), rodina a práca zrýchlia návrat, recidíva je možná. Trvalý trest hráč nikdy nemá.
**Mesto:** podiel závislých v % znižuje výkon práce a spokojnosť, pribúda krádeží a zadlžených domácností. Majiteľ domu to vidí na svojich stálych hosťoch: najlepší zákazník raz nepríde.

**Pozornosť stráže** sa neukazuje číslom, len znakmi: strážnik postáva oproti, stály hosť prestal chodiť, výčapník si pýta voľno.
**Razia:** stráž zabúcha a hráč má minútu: schovať tovar za falošnú stenu, spáliť knihu hostí (prídeš o dlhy aj tajomstvá v nej), ponúknuť peniaze, alebo otvoriť a spolupracovať. Keď hráč nie je pri dome, rozhodne správca podľa povahy. Výsledok: pokuta, zhabanie zakázaného tovaru a dôkazov, zatvorenie na 3 dni, pri dôkazoch súd.
**Skorumpovaný strážnik** dáva vedieť o raziách. Je to však svedok: postupne chce viac, a keď padne, povie mená. Vyšetrovanie ide po reťazi strážnik → správca → majiteľ → radca.

**Vojny gangov** (rozhodnuté 4C) majú štyri stupne: napätie → výpalné a rozbité sály → otvorená vojna → mier alebo nástupca. Vo vojne umierajú členovia gangov, vyhadzovači a strážnici, môže zahynúť aj dospelý okoloidúci. Deti sa bojov nezúčastňujú a nie sú ich cieľom. Mŕtvy má meno, pohreb a rodinu, ktorá si to pamätá; po vodcovi nastúpi dedič. Mesto vidí prázdne ulice a pokles tržieb všade. Vojna má strop mŕtvych podľa veľkosti osady, aby ju nevyľudnila, a končí mierom v pivnici, zásahom stráže alebo vyčerpaním. Bloky hráča neničí.

**Súperi (NPC):** *Tichá Magda* vedie druhý dom a obchoduje s tajomstvami, *bratia Kolárovci* vyberajú výpalné a pašujú, *Havran* dodáva látky. Štvrte si delia podľa vplyvu v %. Dá sa s nimi spojiť, podplatiť ich, udať alebo vytlačiť lepším podnikom.

## 9. Napojenie na mody
| Mod | Čo dodá | Čo dostane |
|---|---|---|
| **Economy** | účtovná kniha, register firiem, kvalita a výber zákazníkov, nebankovka, audítor, noviny, magnáti, záznam stôp | nový typ firmy, alkohol ako tovar, tajomstvá o firmách a magnátoch, dlžníci |
| **Civilization** | dospelí obyvatelia s povahou, prácou a rodinou, budovy, ošetrovňa, stráže | nočný život, závislosť a liečba, spokojnosť, kriminalita |
| **Governance** | či je dom a látka povolená, zdanená alebo zakázaná, súd, tresty | kompromitovaní politici, úplatky, hlasy pod nátlakom, téma volieb |
| Maritime, World neskôr | pašovanie po mori, cudzie látky | odbyt |

Kým Governance nie je, zákon určuje hráč v radnici troma prepínačmi (nevestince, alkohol, látky: povolené / zdanené / zakázané) a prípad rozhodne jednoduchý súd radnice. Bez Economy podsvetie nebeží, ostane len krčma s pivom.

## 10. Obrazovky (rámec REALMS, rám: zamat, mosadz, červený lampáš)
- **Dnešný večer:** tržba, hostia, nálada v %, kto pracuje, čo sa stalo.
- **Ľudia:** zmluvy, mzdy, zručnosti, vernosť.
- **Tajomstvá:** zoznam vľavo, vpravo zdroj, stupeň, kto o tom vie a päť volieb.
- **Pivnica:** sudy, zrenie, skrýša.
- **Dlžníci:** kto, koľko, od kedy, čo s tým.

## 11. Poradie a testy
| Časť | Obsah | Kedy | Dôvod |
|---|---|---|---|
| **P1 Alkohol** | tri nápoje, sud, pálenica, podnapitosť | s C3 (krčma) | krčma ho potrebuje tak či tak |
| **P2 Nevestinec a tajomstvá** | palác, tanec, nútení ľudia, tajomstvá, vydieranie, udalosti v pivnici | po C6 (peniaze) | potrebuje dospelých s povahou (C4) a skutočné dlhy a firmy |
| **P3 Látky a zákon** | látky, návyk, liečba, razie, korupcia stráže, vojny gangov | s C7 (mesto, stráže) | bez stráží a ošetrovne by látky nemali následky |

**Testy:** dieťa sa nedá zamestnať ani obslúžiť (aj cez API) · tajomstvo nevznikne bez skutočnej udalosti · vydieranie 30 dní po sebe nezarobí viac než poctivý dom · druhá kasa vždy zanechá stopu a súčet v knihe sedí · každý nútený sa dá oslobodiť a nútený dom za 60 dní nezarobí viac než platený · vojna neprekročí strop mŕtvych a nezasiahne dieťa · návyk sa dá vždy vyliečiť · razia nikdy nezoberie nesúvisiaci predmet ani blok · 1000 obyvateľov a 5 domov v dennej dávke.

## 12. Riziká a riešenie
- **Málo tajomstiev v malej osade.** Dom preto láka aj hostí zvonka: kupcov, magnátov, posádky vozov.
- **Vydieranie ako najlepší zárobok.** Rastúci odpor obetí, starnutie tajomstiev a test 30 dní.
- **Látky ako čistá výhoda.** Účinok sa opakovaním skracuje; ak pri hraní vyjde iskrík ako povinnosť pre baníka, oslabí sa.
- **Priveľa systémov naraz.** Preto tri časti; každá je hrateľná sama.

## 13. Rozhodnutia zakladateľa k otázkam (23. 12. 2026, 12:41)
1. **A** – návyk platí aj pre hráča, vždy liečiteľný.
2. **A** – vydierať sa dajú aj hráči, len hernými faktami o ich firmách a dlhoch; server to môže vypnúť.
3. **A** – kým nie je Governance, hráč v radnici prepína povolené / zdanené / zakázané.
4. **C** – aj vojny gangov s mŕtvymi. Dlho neliečený závislý môže zomrieť, ak je v svete zapnutá smrť.
5. **A** – tri časti podľa kapitoly 11.
