# Civilization – podsvetie (nevestince, alkohol, látky, tajomstvá)

23. 12. 2026. **Koncept, žiadny kód.** Smer zadal zakladateľ, mechaniky sú **návrh** a čakajú na schválenie.
Dopĺňa koncept celého modu (`13-koncept-celeho-modu.md`, PR 13) a drží sa princípu [podvody a ich odhalenie](../02-podvody-a-odhalenie.md).
Vizuálny náhľad: artefakt „Podsvetie REALMS“.

## 0. Dohodnuté so zakladateľom (23. 12. 2026)
- Podsvetie je **priamo v Civilization**, nie samostatný doplnok.
- Podnik je **nevestinec**, nie nočný klub. Pracujú v ňom tanečnice a tanečníci, tancuje sa, rozpráva a obchoduje s informáciami.
- **Sex ani nahota v hre nie sú.**
- Patria sem aj alkohol a drogy, aby hra viac vtiahla.
- Mod sa verejne vydať neplánuje. Ak sa to zmení, obsah sa upraví.

## 1. Podsvetie jednou vetou
Nevestinec zarába na pití a zábave, ale jeho skutočný tovar sú tajomstvá: kto ich má, má v hrsti mesto, kým niekto nemá v hrsti jeho.

## 2. Pevné hranice (predpoklady, zapracované do pravidiel hry)
1. **Len dospelí.** Zamestnať, obslúžiť aj pustiť dnu sa dá iba obyvateľ v dospelom veku. Kontroluje to server nad záznamom obyvateľa, nie obrazovka. Dieťa sa v dome nikdy neobjaví.
2. **Sex sa neukazuje, nepredáva ani nenaznačuje.** V ponuke je vstup, nápoj, tanec, stôl a rozhovor v salóniku. Postavy sú oblečené.
3. **Práca je dobrovoľná.** Zmluva, mzda, výpoveď. Zamestnanec môže hosťa odmietnuť. Nútenie k práci v hre nie je.
4. **Látky sú vymyslené**, bez skutočných názvov, zloženia a postupov.
5. **Tajomstvá sú len herné fakty** (dlhy, firmy, úplatky v hre). Hra nikdy nečíta čet, súkromné správy ani inventár skutočného hráča.
6. **Podsvetie neničí stavby** a neberie nič, čo s prípadom nesúvisí. Zhabať sa dá len zakázaný tovar a dôkazy.
7. V nastavení sveta je prepínač: plné / bez látok / vypnuté. Ostatné časti modu od podsvetia nezávisia, takže prípadná úprava pred zverejnením je lacná.

## 3. Nevestinec ako podnik
**Hráč môže byť:** majiteľ, hosť, starosta, ktorý ho povolí alebo stíha, alebo ten, koho v ňom vydierajú. Domy majú aj NPC.

**Tri podoby, každá v troch úrovniach na tej istej parcele** (šenk s pódiom → dom s lóžami → palác):
| Podoba | Charakter | Výhoda | Slabina |
|---|---|---|---|
| Hrazdený dom v uličke | teplý, tesný, ľudový | veľa hostí, veľa klebiet | cez tenké steny počuť |
| Kamenný palác | galéria, lóže, vlastný dvor | magnáti a radcovia, silné tajomstvá | drahý, všetkým na očiach |
| Pivnica pod krčmou | klenby, zadný východ | nenápadná, dobrá na čierny tovar | menej hostí, zlý vzduch, hrozí požiar |

**Miestnosti:** vstup, sála s pódiom, výčap, lóže, salónik, šatňa a izby zamestnancov, kancelária, pivnica, zadný východ.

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

**Ľudia:** tanečnica/tanečník, spoločníčka/spoločník (rozpráva sa s hosťami, zbiera reči), výčapník, hudobník, vyhadzovač, správca. Každý má zručnosti **tanec, výrečnosť, mlčanlivosť, vernosť**. Dobre platený človek mlčí. Zle platený odíde ku konkurencii **aj s tým, čo počul**.

**Večer v dome:** lampáš sa zažne → hostia prídu podľa povesti, ceny a nálady (rovnaký výber ako pri predajniach Economy) → pije sa, tancuje, hrá hudba → jazyky sa rozviažu → pred ránom správca zapíše tržbu a reči. Kým je hráč preč, večer sa vypočíta v dennej dávke. Pri vypnutej hre nič.

## 4. Peniaze
- Nový typ firmy v registri Economy: **Nevestinec** (živnosť až a.s.). Všetky peniaze sú v účtovnej knihe Economy.
- **Cieľové zloženie príjmu dobre vedeného domu** (návrh na ladenie): nápoje 45 %, vstup a lóže 25 %, tanec 10 %, informácie 20 %. Sumy v € až po prepočte čísel Economy.
- **Náklady:** mzdy a podiel zo sprepitného, nápoje, hudba, ochranka, nájom, daň, prípadne výpalné.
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
**Návyk 0–100 %** má každý obyvateľ aj hráč (otázka 1). Počíta sa raz za deň.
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
| **P2 Nevestinec a tajomstvá** | dom v troch podobách, ľudia, tajomstvá, vydieranie | po C6 (peniaze) | potrebuje dospelých s povahou (C4) a skutočné dlhy a firmy |
| **P3 Látky a zákon** | látky, návyk, liečba, razie, korupcia, súperi | s C7 (mesto, stráže) | bez stráží a ošetrovne by látky nemali následky |

**Testy:** dieťa sa nedá zamestnať ani obslúžiť (aj cez API) · tajomstvo nevznikne bez skutočnej udalosti · vydieranie 30 dní po sebe nezarobí viac než poctivý dom · druhá kasa vždy zanechá stopu a súčet v knihe sedí · návyk sa dá vždy vyliečiť · razia nikdy nezoberie nesúvisiaci predmet ani blok · 1000 obyvateľov a 5 domov v dennej dávke.

## 12. Riziká a riešenie
- **Málo tajomstiev v malej osade.** Dom preto láka aj hostí zvonka: kupcov, magnátov, posádky vozov.
- **Vydieranie ako najlepší zárobok.** Rastúci odpor obetí, starnutie tajomstiev a test 30 dní.
- **Látky ako čistá výhoda.** Účinok sa opakovaním skracuje; ak pri hraní vyjde iskrík ako povinnosť pre baníka, oslabí sa.
- **Priveľa systémov naraz.** Preto tri časti; každá je hrateľná sama.

## 13. Zásadné otázky (odporúčanie je vždy A)
1. **Návyk hráča.** A: platí aj pre hráča, vždy liečiteľný. B: len pre NPC, hráč má iba krátke účinky.
2. **Hráč proti hráčovi.** A: vydierať sa dajú aj hráči, ale len hernými faktami o ich firmách a dlhoch, server to môže vypnúť. B: len NPC.
3. **Zákon pred Governance.** A: hráč v radnici prepína povolené / zdanené / zakázané. B: látky sú vždy zakázané, dom vždy povolený.
4. **Ako ďaleko idú následky.** A: bitky a zranenia, vraždy nie; dlho neliečený závislý môže zomrieť, ak je v svete zapnutá smrť. B: nik nikdy nezomrie. C: aj vojny gangov s mŕtvymi.
5. **Poradie.** A: tri časti podľa kapitoly 11. B: celé naraz až po C7.
