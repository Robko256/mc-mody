# Supreme: schválený návrh (25. 12. 2026)

Doplnenie `01-concept.md`, kapitola 2. Kde sa líši, platí tento dokument. Zakladateľ návrh schválil 25. 12. 2026 o 01:55. V kóde od 29. 12.; čo sa zmenilo a ako to funguje, je v `18-supreme-v-hre.md`.

## 1. Rozhodnutia zakladateľa
- Supreme je ten, čo bol pred všetkým. Vládne vlastným dimenziám. Táto ho fascinuje a Elita je posledná, ktorú si nechal: má vládnuť s jeho radami a podľa jeho príkazov.
- Riadi ho hra, vie o ňom len zakladateľ a odmenou nikdy nie je nová moc.
- Jeho cieľom **nikdy** nesmie byť oslabiť Elitu. Cez ňu ovláda štáty a impériá.
- Ciele prichádzajú v intervaloch herných polrokov a rokov, nie neustále.
- Na začiatku dá pokoj a uvádza do hry. Pokoj skončí až pri majetku **10 000 000 €**, dovtedy Supreme do jeho života nezasahuje (25. 12. 02:14). Zakladateľ má mať ťažšie podmienky a dlhšiu cestu.
- Zakladateľ aj ostatní členovia Elity musia môcť majetkovo výrazne rásť. Ich banky, poisťovne a investície majú stále najlepšiu reputáciu a sú najstabilnejšie (25. 12. 02:03).
- **Zmena 25. 12. 02:28:** výhody vo finančnom sektore má len zakladateľ, ostatní členovia nie (nechce konkurenciu). Platné znenie a kód: `03-integracia.md`.
- Je aj sprievodca, nie len pán. Niekedy sa nudí a nezaujíma sa.
- Hovorí ústami cudzích ľudí.
- Najvyšší trest je **pozastavenie** schopností. Trvalé odobratie ani výmena vo vedení od Supreme neexistujú.
- Smrť zakladateľa: Supreme ho vráti na trón v sieni, nič nestratí, dlží jeden cieľ, ktorý sa nedá odmietnuť.
- V sieni siedmich nie je. Volá sa na dvore dimenzie zakladateľa.
- Stôl v sieni má sedem strán. Každý člen má inú rezidenciu, nie prefarbený palác zakladateľa.

## 2. Podoba a vyvolanie
![Supreme na dvore](img/supreme-na-dvore.jpg)
- Čierne slnko so zlatým okrajom, zlomené kamenné kruhy, okolo sedem malých svetov (jeho dimenzie). Bez rúk, tela, tváre a oblečenia. Biela a zlatá nepatria žiadnemu členovi.
- V dlažbe pred bránou paláca je sedemcípa hviezda. Zakladateľ sa postaví do stredu a vypustí obyčajnú moru. Svetlo vybledne, vodopády zastanú, hviezda sa rozsvieti, mora zmizne v slnku.
- Funguje aj pri pozastavených schopnostiach. Skončí sa, keď odíde sám alebo zakladateľ vystúpi z hviezdy.
- Entitu, efekty aj zmenu okna posiela server **len zakladateľovi**, ostatní ich nesmú dostať ani v dátach.
- Mimo dvora osloví zakladateľa cez NPC (biele oči, jedna veta) a pozve ho na dvor.

## 3. Rytmus (rok 56 dní, polrok 28)
| Kedy | Čo |
|---|---|
| Úvod | Pokoj, krátke uvedenia (prvá premena, prvá firma, prvý vstup do siene), rady a jeden skúšobný cieľ bez trestu. Končí, keď čistý majetok zakladateľa drží 7 dní aspoň 10 000 000 € (časť 7). Žiadna časová hranica. |
| Začiatok ďalšieho roka | Môže dať veľký cieľ na celý rok, v polovici ho len skontroluje. |
| Iný polrok | Menší cieľ na polrok, rada alebo nuda (voľno). |
| Mimo toho | Len na zavolanie, pri smrti alebo zvrate cieľa. |

- Naraz je len jeden cieľ. Dlh za smrť je najbližší polročný cieľ, ďalšie smrti ho nenásobia.
- Lehota stojí, keď sa nehrá alebo sa čas pretáča príkazom. Bežný spánok sa ráta.
- Rada je zadarmo a nepovinná. Nuda nemení dôveru ani schopnosti, nenastane dvakrát po sebe ani počas pozastavenia.

## 4. Ciele
- Skladba: čin, koho sa týka, podmienka, lehota, zvrat uprostred. Časti musia k sebe sedieť, nespájajú sa náhodne.
- Výber podľa stavu sveta (banky, trh, voľby, vojny, nálady, firmy) a dvoch z piatich túžob: rovnováha, veľkosť, rešpekt, tajomstvo, zmena. Túžby sa raz za rok vymenia a hráč ich nevidí.
- Tvrdé pravidlá: aspoň dve cesty k splneniu; Elita musí vyjsť silnejšia; nikdy nemieri na člena Elity, podnik, bytosti ani trezor zakladateľa, ani na majetok iného skutočného hráča; posledných 12 cieľov a zvratov sa neopakuje; cieľ stojí na údaji, ktorý hra meria.
- Keď sa cieľ stane nemožným bez viny hráča, zruší sa bez trestu.
- **Prvá verzia:** banky, voľby, vojny, nálady a firmy. Ciele o konkrétnych ľuďoch až po prerobení NPC. Bez externej AI. Odhad obsahu: aspoň 20 činov, 15 podmienok, 15 zvratov.

## 5. Dôvera a pozastavenie
Začína na 70 %. Hráč číslo nevidí, vidí okno s morou v sieni: ľavé krídlo je Autorita, pravé Esencia, telo premena.

| Výsledok | Dôvera |
|---|---|
| V duchu zadania, výsledok vydržal 7 dní | +12 % |
| Splnené, ale podmienka obídená alebo sa to rozpadlo | −6 % |
| Nesplnené (podľa snahy) | −10 až −18 % |
| Proti nemu alebo prezradenie | −35 % |

- Pod 60 % varovanie, pod 40 % zaspí jedna schopnosť, pod 30 % druhá, pod 20 % všetko (aj premena, teleportácia a rýchla regenerácia).
- Ostáva: vedenie Elity, vstup do dimenzie, trezor, peniaze a firmy. Amoky a ultrakumy nezaniknú, len im nemožno rozkazovať. Elita sa o pozastavení nedozvie.
- Návrat: jedna úloha navyše splniteľná bez moci. Potom sa všetko vráti a dôvera začne na 70 %.
- Vysoká dôvera dáva voľnosť: výber z dvoch cieľov, jedno odmietnutie bez trestu, jedna otázka za polrok, možnosť požiadať o pokojný polrok.

## 6. Sieň a rezidencie
![Stôl siedmich](img/stol-siedmich.jpg)
- Stôl so siedmimi stranami a sedemcípou hviezdou, rovnakou ako na dvore. Miesto má farbu člena: zakladateľ fialová (najvyššie), nekromant zelená, voľné sivé. Farba člena je jeden údaj, ktorý mení aj oblohu, hmlu a svetlá jeho ostrova.

![Náčrty rezidencií](img/rezidencie-clenov.jpg)
- Vyhradiť miesto na šesť ostrovov, z každého vchod rovno do siene. Obrázky sú len smer (nekromant, dimenzionista, architekt snov), stavby sa navrhnú pri jednotlivých členoch.

## 7. Majetok Elity
Rozhodnutie zakladateľa je v časti 1, čísla a spôsob sú návrh.

**Koniec pokoja: 10 000 000 €** (rozhodnutie zakladateľa). Počíta sa čistý majetok (hotovosť, akcie, fondy, peniaze firiem mínus dlhy), ktorý Economy už denne vedie v `power/StandingBook`. Na pôvode peňazí nezáleží, rátajú sa aj pridané príkazom. Číslo je v nastaveniach. Podmienka 7 dní je návrh. Neskorší pokles majetku pokoj nevráti.
- Do tej hranice Supreme nedáva záväzné ciele, netrestá a dôvera sa nemení. Zakladateľ ho môže zavolať po radu.
- Smrť pred hranicou ho vráti na trón bez dlhu (návrh).

**Výhoda zakladateľa** (pôvodne všetkých členov; od 25. 12. 02:28 banka, poisťovňa a investičná spoločnosť len zakladateľovi, v kóde `economy/api/Prestige`, podrobnosti `03-integracia.md`):
| Firma | Čo dostane |
|---|---|
| Banka | Reputácia neklesne pod 90 zo 100, bežné banky samy rastú len po 80. Zlé správy a fámy ju nedostanú do paniky. |
| Poisťovňa | Najvyššia dôvera klientov v meste, preto najviac zmlúv. Zamietnutie škody ju nezhorší pod túto hranicu. |
| Investičná spoločnosť a fondy | Dôvera neklesne pod 90 %, bežný začiatok je 50 %. Klienti pri poklese trhu neutekajú. |
| Ostatné firmy | Nižší úrok na úver a prednosť pri zákazkách, ktoré nerozhoduje iný hráč. |

- Rast ide cez skutočných klientov, vklady a zákazky. Nikdy nevznikajú peniaze z ničoho, kniha musí sedieť.
- Stabilná neznamená nesmrteľná: výhoda chráni pred panikou, fámami a stratou dôvery. Zlé úvery alebo prečerpaný kapitál stoja majiteľa peniaze ako každého.
- Výhoda platí od určenia zakladateľa a ostáva aj pri pozastavených schopnostiach, aby trest neoslabil Elitu. Zanikne uvoľnením pozície.
- Ostatní členovia výhodu vo finančnom sektore nemajú; ostáva im len lacnejší úver pre bežné firmy (návrh).
- Verejne pôsobí ako dobré meno majiteľa. Hra nikde nenapíše, že firma patrí Elite.
- Domáci trh má strop, lebo vklady a kupujúcich má mesto len toľko, koľko má ľudí. Veľké majetky preto majú vznikať vo viacerých mestách a štátoch, čo sedí s cieľmi Supreme.
- Technicky: háčik `Prestige` v Economy, Elite ho napĺňa (hotové 25. 12.). Economy o Elite nevie. Chýba simulácia, či banka Elity nevytlačí všetky ostatné (cieľ: najväčšia, ale nie jediná).

## 8. Odložené
Vzbura proti Supreme nie je v prvej verzii.
