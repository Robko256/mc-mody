---
name: economy-kontext
description: Skrátený prehľad schválených rozhodnutí MAGNÁT Economy (peniaze, banky, trh, firmy, fondy, NPC, imperátor, vydavateľstvo). Použi pred akoukoľvek prácou na Economy namiesto čítania docs/economy.
---

# MAGNÁT Economy – rozhodnutia (skrátene)
Zdroj pravdy sú `docs/economy/03–19`. Čísla sú ilustračné, ladí sa až po prototype. Princíp: moderné finančné mechanizmy v stredovekom svete; každý podnik zarába hlavne vlastníkovi; sloboda s následkami; hráč nič neúčtuje – hra počíta a vysvetľuje (edukácia).

## Čas
Herný deň = 20 min. Mzdy, nájmy, úroky denne. Poistné, výsledok firmy, sadzba CB raz za 7 herných dní (maximum); ťahy NPC magnátov náhodne, hod v dennej dávke. Pri vypnutej hre nič.

## Peniaze (03, 04)
- **Mena € (21.12.2026, docs/economy/25):** bez krytia, žiadne mince; hotovosť = bankovky 1/10/100 € (vydáva len CB). Predmet karty = „Karta“/„Card“. Bežné účty v bankách; väčšina peňazí je zostatok.
- Platba cez terminál (vydáva banka pod svojou značkou, poplatok). Výber v pobočke/bankomate; cudzí bankomat = poplatok. Hotovosť obmedzená (banka objedná mince od CB, doručenie do 1 herného dňa; veľký výber ohlásiť).
- Karta funguje len vo vlastnej sieti banky; aliancie bánk môžu zdieľať siete.
- Nové peniaze: úvery CB bankám + výkup diamantov a smaragdov (lapis nie, 20.12.2026) s limitom za 7 dní a klesajúcou cenou. Nie železo/zlato.
- CB: sadzba podľa inflácie (košík cien), povinné rezervy (nezverejnené), zúčtovanie medzi bankami raz denne + medzibankový trh, licencie a dohľad (pokuta → obmedzenie → odobratie, verejne), fond ochrany vkladov + záchrana veľkej banky. Zisky CB do pokladnice sveta. Cieľ inflácie nastavenie servera, predvolene mierna.
- Jedna mena teraz, meny civilizácií neskôr.

## Účty a evidencia (03, 10)
Účet: domácnosti + významné osoby + firmy. Evidencia ako karty: výpis, výsledok firmy (7 dní), majetok a dlhy; 3–5 čísel, graf, 1 veta vysvetlenia. Platený NPC účtovník/aktuár varuje pri problémoch.

## Trh (05, 06, 07)
- Mesto: cena podľa zásob, spotreby obyvateľov a udalostí. Trhovisko: hráči, NPC firmy, mesto; objednávky okamžité, s limitom, dodávka vopred. Tovar v sklade trhoviska. Mestské + súkromné trhovisko. Cenník s grafom.
- Medzi mestami: zásielka (dátový záznam, príde o pár dní), neskôr karavány. Protistrany: NPC obchodné domy → cudzie mestá → civilizácie (World). Vyváža len podnik, faktórie. Riziká: meškanie/straty. Platba: záruka banky (akreditív). Fyzické služby len pobočkou, papierové aj na diaľku.
- Burza: akcie + dlhopisy. NPC burza + burza investičnej spoločnosti (a.s.). Vstup: podmienky, hráčske firmy schvaľuje vlastník burzy s odporúčaním systému. Cena: trh + NPC investori + nálady. Dividendy: predstavenstvo (volí valné zhromaždenie, NPC manažéri). Prevzatie: povinná ponuka nad prah. Obchoduje sa cez investičnú spoločnosť. Slepé párovanie objednávok. V kóde od Fázy 2 (docs/economy/30): hráčska a.s. na burzu pri imaní ≥ 50 000 €, 3 zo 4 ziskových výkazov, ≥ 5 % akcií, poplatok 10 000 €; zmena formy živnosť → s.r.o. → a.s.

## Firmy (09, 03)
Katalóg typov (prvovýroba, remeslá, stavebníctvo, developer, obchod, doprava, služby, hotel, SBS, financie, holding). Formy: živnosť, 1-os. s.r.o., s.r.o., a.s.; finančné firmy nie živnosť; banka a poisťovňa len a.s.; holding len a.s. Plná licencia (banka, poisťovňa, investičná spoločnosť) / ľahká (nebankovka – nesmie brať vklady, zmenáreň, SBS, exekútor, audítor, úverový register). Doplnkové činnosti namiesto nových firiem. Založenie: typ+forma → peniaze → register → prevádzka → ľudia; bez limitu počtu. Pri vypnutej hre nič.

## Regulácia (08)
Verejné len: cenník, výška kapitálu banky, kroky dohľadu. Dlžníci a rezervy nie. Kapitál bez pevného pomeru – trh trestá (reputácia, drahšie pôžičky, vyšší príspevok), doplnenie dlhopismi. Úvery vlastným firmám bez limitu, riziko nesie vlastník. Veľkí platia viac; systémové inštitúcie vyšší kapitál.

## Banka (12)
Konfigurátor (+ šablóny), neskôr skupiny klientov a balíčky. Klienti vyberajú podľa ceny, siete, reputácie, vernosti; odhad počtu klientov sa neukazuje. Úvery: automat (príjem + úverový register), nad hranicou vlastníka ručne, zástava (automat cien). Zisk: výber nad minimum licencie. Run na banku viditeľný (rad, noviny, klebeta).

## Poisťovňa (13, 02)
Štatistika + obhliadka (tma = creeper). Aj súkromné stavby do odhadu automatu cien. Kryté: príroda, moby, cudzí hráč (regres); vlastná škoda nie. Plnenie budov opravou, tovar max trhová cena – podvod sa neoplatí. Aktuár platený. Spory teraz poisťovňa. Zaistenie NPC + činnosť poisťovne. Produkty: majetok, zásielky, zástavy/úvery. Jednoducho.

## Investičná spoločnosť (14)
Fondy → stratégie → portfólio klienta. Poplatky: vstupný (jednorazový podľa pásiem; z cieľovej sumy vopred; z cieľovej sumy priebežne; z každej platby; prekročenie cieľovej sumy; doplatok pri zmene stratégie; nevratný), správa z hodnoty portfólia (denne, strhávaná po 7 dňoch), podiel z výnosu s high water mark, výstupný, prevody. Investovanie ľubovoľne. 5 bežných fondov s posuvným pomerom: peňažný, dlhopisový, akciový (prepínač index), zmiešaný (prepínač zaistenie), realitný; distribučný/akumulačný. Výpočet raz denne: pevné (sadzba CB) / z hry / náhodné (vonkajší svet, 1 číslo za deň). FKI: PE (+ private credit; NPC správca + firmy riadené vlastníkom; životnosť), hedge (len arbitráž), infraštruktúrny; vstup bohatí, do PE aj chudobnejší. Predaj priamo alebo cez povolených (banka, poisťovňa).

## Nehnuteľnosti (11)
Parcely od mesta, voľný obchod. Cena: poloha, dopyt, rast okolia (automat cien). Developer aj celé štvrte. Kupci: hráči, firmy, NPC domácnosti, mesto. Hypotéky, zálohy, realitný fond. Ochrana stavby + prístup nájomcu. Údržba a škody (creeper pri tme).

## Holding (15)
Od 51 % dcéra. Manažér voliteľný pri každej dcére. Jedna obrazovka skupiny. Dividendy hore, pôžičky dole, platby v skupine bez poplatkov, ručenie len vkladom (ak sa zaručí, platí). Synergie: spoločná pobočka, predaj krížom, spoločný NPC tím, spoločná značka (aj zlá), tok peňazí, spoločné dáta.

## NPC ekonomika (16)
Domácnosti ako 12 skupín na mesto (3 triedy × 4 povahy), denne mzda → výdavky → úspory podľa povahy. Výber inštitúcií podielmi. NPC firmy = záznamy (vznik podľa ziskovosti + limit mesta, cena = náklady + marža, úvery, rast, krach). 2–4 NPC magnáti (holdingy s povahou, ťah raz za 7 dní, krachujú skôr). Udalosti zriedka. Postavy len zobrazenie pri hráčovi.

## Imperátor (18)
Vrstva 1 vplyv (pre všetkých): rastie s veľkosťou; zásahy stoja vplyv – posun ceny, klebeta, tlak na mesto, lobing, dôvera (run sa vyhne bankám s vysokou dôverou), vlastné noviny zakladateľa. Vrstva 2 cheaty (singleplayer, admin servera ak povolené): ceny, CB, udalosti, všetky informácie, NPC, dôvera a imunita voči runu, obsah novín; denník zásahov.

## Vydavateľstvo a médiá (19) – koncepcia sa ešte dokončuje
Firma „vydavateľstvo“ (s.r.o./a.s.): tlačiareň, papier, atrament, NPC redaktori, stánky. Obsah generuje systém zo šablón z herných dát (bez AI/API); fakty/komentár/odhad oddelené; vlastník volí titulku. Príjmy: predaj, predplatné (7 dní), reklama, povinné oznámenia. Vydanie predvolene raz za 2 herné dni. Médiá: Noviny (najvyššia dôvera), Magazín (rebríček magnátov), Plagáty. Vyradené: bulvár, hlásateľ, kurzová tabuľa. Čitatelia (NPC) reagujú hneď, ostatní s oneskorením; klebeta, ktorá sa nepotvrdí, znižuje dôveru. Skrytá holubia pošta pre vlastníkov so spravodajskou licenciou (o 1 deň skôr). Noviny ako predmet = kópia záznamu. **Fáza 1: len mestská nástenka zadarmo (cenník, sadzba); vydavateľstvo až Fáza 3.** Governance neskôr: médiá silne ovplyvňujú verejnú mienku NPC.

## Implementované (20)
Míľnik 1: mena (od 21.12. € a bankovky 1/10/100 namiesto zl. a mincí), jedna podvojná kniha (`core/Ledger`), CB (výkup, úvery API, hotovosť v obehu), pokladňa CB (len výkup), denník udalostí (`EconomicEventPosted`). Podrobne docs/economy/20.
Míľnik 2: Mestská banka (`core/CommercialBank`): prepážka, bankomat (karta, limit 300/deň), trezor s objednávkou mincí od CB, ohlásený výber, platobná karta (kópia, nová zneplatní starú), terminál (poplatok 1 % platí obchodník). Podrobne docs/economy/21.

## Fáza 1 (17)
Mince, účty, CB; pobočka, bankomat, terminál; trh v meste a trhovisko; zakladanie firiem; banka hráča s konfigurátorom; NPC domácnosti a 1–2 NPC banky; výpis a výsledok firmy. Mestská nástenka (19). Singleplayer, jedno mesto. Technika: MC 26.1.2, NeoForge 26.1.2.130, Java 25, mod `realms_economy` v `economy/`.

## Zmeny zakladateľa 22. 12. 2026 (docs/economy/32, majú prednosť pred textom vyššie)
Zákazníci nevyberajú len podľa ceny: kvalita, meno, zásoba, blízkosť, reklama, cena (platí pre všetky firmy aj noviny); hra neradí zlacniť. Výnos z fondu na účte do 3 herných hodín. Firma sa volá svojím názvom, nie menom hráča. Žiadny magazín; jedny mestské noviny na mesto, ďalšie len hráči. Ťahy magnátov náhodné. Šachový stôl len ukazuje postavenie, zasahovať do trhu môže len operátor, body vplyvu zrušené. Private equity neukazuje hodnotu ani výsledok vopred. Cudzie meny až s Governance. Nikde zlomky, všade %. Operátor vie prepísať každé číslo a určiť, ako sa čo vyvinie. Podvody zanechávajú stopy a raz sa odhalia (docs/02).

## Zjednodušenie zakladateľa 26. 12. 2026 (docs/economy/60, má prednosť pred všetkým vyššie)
Economy bola „strašná byrokracia“. Podnik na jeden klik, 26 druhov hneď, jedna cena otvorenia, nič sa nezamyká; bez foriem, licencií, poplatkov a presunov peňazí (peniaze podniku = peniaze majiteľa). Vlastné ceny a čísla ostávajú. Poisťovňa preč úplne. Banka deväť čísel bez hotových štýlov, „komu požičiaš“ nikdy. CB je digitálna appka, nie budova. Účtovník stráži mzdy a objedná tovar, audítor dá známku A–E (nie detektív), terminál je vylepšenie z banky. Namiesto pečate 64 mocí v 8 skupinách. Zmluvný a šachový stôl a dodávka vopred zrušené.
