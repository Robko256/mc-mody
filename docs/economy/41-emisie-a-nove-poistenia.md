# 41 – Emisie dlhopisov, sporenie zo mzdy a nové poistenia

Stav: **Návrh** (23.12.2026). Zakladateľ súhlasil s investičnou časťou („Investície súhlasím“) a k poisteniu chce najprv nové koncepty. Bod 2.1 a 2.2 naprogramované (výsledok v bode 2.5), z poistení koncepty A a B (bod 3.1). Body 2.3, 2.4 a koncepty C až E ostávajú návrhom. Sumy v bodoch 2.1 až 2.3 sú pôvodné odhady, namerané čísla sú v bode 2.5.

## 1. Prečo to nejde len zmenou čísel

- Investičná spoločnosť dnes zarába poplatok zo spravovaného majetku. Domácnosti už držia vo fondoch 40 až 90 % majetku; vyšší podiel v simulácii spôsobil defláciu (mzda 240 → 180 €).
- Peniaze vložené do fondov dnes ležia na účte fondu. Výnos fondu je vypočítaný z trhu a vyrovnáva sa s účtom burzy. Fond nikomu nepožičiava, takže peniaze z obehu miznú.
- Poisťovňa poisťuje len domy domácností a vybraté poistné tiež len leží na účte.

Väčší zisk preto potrebuje nové toky peňazí, nie vyššie percentá.

## 2. Investičná spoločnosť (schválené na tvorbu)

### 2.1 Emisie dlhopisov firiem a mesta
- Zdravá firma NPC si raz za herný rok požičia na rozvoj vydaním dlhopisu (návrh: do 28 dní miezd). Mesto vydáva dlhopisy na svoj rozpočet.
- Emisiu zariadi investičná spoločnosť (hráčova alebo Mestská investičná). Vezme si províziu 3 % zo sumy; výšku si hráč nastaví v rozsahu 1–5 % a firmy vyberajú podľa ceny a mena.
- Dlhopisy kúpia dlhopisové a zmiešané fondy z peňazí, ktoré im dnes ležia na účte. Peniaze sa tak vrátia do obehu: firma z nich platí mzdy a rozširuje výrobu.
- Firma platí úrok každých 7 dní a na konci dlhopis splatí alebo vydá nový. Pri krachu firmy fond o časť peňazí príde (skutočná strata fondu).
- Technika: fond dostane údaj „požičané“, účet fondu + požičané = majetok podielnikov; firma dostane zoznam dlhopisov. Oboje sa ukladá so svetom. Pravidlo účtovnej knihy (súčet nula) ostáva.
- Odhad: emisie 1–2 mil. € ročne, provízie 30–60 tis. € pre všetkých sprostredkovateľov spolu.

### 2.2 Sporenie zo mzdy
- Domácnosť posiela do fondov malé percento z každej výplaty (návrh 2 %, vzdelanejší viac). Zisky z fondov nepredáva len preto, aby sa vrátila k pôvodnému pomeru.
- Spravovaný majetok tak rastie každý rok. Aby nevznikla deflácia, musí ísť spolu s bodom 2.1 (fondy peniaze požičiavajú ďalej).

### 2.3 Peniaze firiem, mesta a poisťovní vo fondoch
- Firmy držia rezervu v peňažnom fonde, mesto a poisťovne v dlhopisovom. Odhad: +0,5 až 1 mil. € spravovaného majetku, ale s nízkym poplatkom (0,3–0,8 %).

### 2.4 Čo ostáva
- Private equity a hedge fondy už v hre sú; pridať ich do simulácie, aby bol zisk aktívneho hráča doložený číslom.

### 2.5 Naprogramované (23.12., čaká na schválenie náhľadu)

Hodnoty zvolil Claude, menia sa v `config/realms_economy-fondy.toml` (sekcia `emissions`) a `realms_economy-burza.toml` (`payroll_save_bps`).

**Emisie** (`capital/EmissionDesk`, `capital/BondBook`)
- Zdravá firma NPC vydá dlhopis najviac do 28 dní svojich miezd, splatný o 56 dní. Peniaze minie do 28 dní: 70 % dostanú ľudia za prácu, 30 % stavebné a banské firmy. Výrobu jej to zdvihne o 3 %.
- Úrok sa platí **každých 7 dní**. Sadzba závisí od známky firmy (A až C), mesto platí najmenej.
- Províziu si hráč nastaví od 1 do 5 % (na začiatku 3 %) a vyberie najhoršiu známku, ktorú prijme (navyše oproti zadaniu). Firma vyberá náhodne, častejšie lacnejšieho s lepším menom. Meno začína na 30 %, splatená emisia +5, nesplatená −20 bodov. Mestská investičná má 3 % a meno 60 %; jej provízia ide do pokladnice mesta.
- Fondy kúpia najviac 80 % emisie, 10 % private credit, zvyšok je 7 dní voľný pre hráčov. Fond smie požičať najviac 85 % dlhopisovej časti majetku.
- Pri splatnosti firma splatí alebo vydá nový dlhopis. Pri krachu dostanú investori zvyšok po banke a pred vlastníkmi; zvyšná strata je skutočná strata fondu.
- Vlastné dlhopisy firiem hráča ostávajú bez sprostredkovateľa ako doteraz.

**Sporenie zo mzdy** (`invest/NpcInvestors`): z každej výplaty 2 / 2,5 / 3 / 4 % podľa vzdelania. Fondy domácnosti predávajú len v kríze, pri nedostatku hotovosti alebo keď prechádzajú k lepšiemu fondu.

**Merania** (simulácia; 4 seedy × 6 rokov, dlhodobá 3 seedy × 10 rokov)

| | Pred | Po |
|---|---|---|
| Zisk investičnej spoločnosti za rok | 11–25 tis. € | 12–43 tis. €, v 6. roku asi 35–37 tis. € |
| Emisie jednej spoločnosti za 6 rokov | – | 21–33, spolu 1,2–1,9 mil. €, provízie 36–57 tis. € |
| Mzda v 10. roku (základ 240 €) | 230 / 232 / 220 € | 226 / 227 / 211 € |
| Dlhopisový fond, medián za rok (najhorší rok) | 4,6 % (+3,0 %) | 5,5 % (−10,2 %) |
| Akciový / zmiešaný / realitný fond, medián za rok | 10,2 / 6,0 / 5,3 % | 9,3 / 6,8 / 6,0 % |
| Akcia zdravej firmy, medián za rok | 10,9 % | 10,8 % |
| Pekáreň dobrá, vlastný tovar (z imania) | 115 % | 120 % |

- Vo fondoch mesta je v 10. roku 2,8 až 3,5 mil. €, z toho 0,8 až 1,0 mil. € je požičaných. Emisie teda defláciu zo sporenia nezastavili úplne: mzda je o 2 až 4 % nižšia než pred týmto míľnikom.
- Nesplatená emisia sa v simulácii investičnej spoločnosti nevyskytla. V simulácii mesta mal dlhopisový fond jeden stratový rok zo 72 (−10,2 %), predtým žiadny.
- Poradie zisku v eurách sa nezmenilo: investičná ostáva pod bankou aj poisťovňou. Ďalší rast by priniesli body 2.3 a 2.4.

## 3. Poisťovňa – koncepty na rozhodnutie zakladateľa

Zakladateľ chce poistenia navrhnúť nanovo. Podklad na výber:

| Koncept | Kto platí | Kedy poisťovňa plní | Prečo to hráča baví |
|---|---|---|---|
| A. Poistenie k úveru | každý, kto má hypotéku alebo firemný úver | strata práce, krach firmy, zničený dom | banka a poisťovňa hráčov spolupracujú alebo si konkurujú |
| B. Poistenie firiem | firmy NPC aj hráčov | požiar skladu, výpadok výroby, stratený náklad medzi mestami | cena podľa rizika odvetvia, obhliadka prevádzky |
| C. Životné a dôchodkové | domácnosti z každej mzdy | dožitie, úmrtie živiteľa | dlhé zmluvy, veľké rezervy na investovanie |
| D. Zodpovednosť a podvody | firmy, banky, audítori | škoda spôsobená klientovi, odhalený podvod | prepojenie s exekútorom a audítorom |
| E. Zaistenie | iné poisťovne | veľká udalosť (požiar štvrte, kríza) | hráč poisťuje poisťovne, vysoké riziko aj zisk |

Spoločné pre všetky: **rezervy poisťovňa investuje** (dlhopisy, fondy) a zarába na nich aj vtedy, keď poistné len pokryje škody. Dnes to v hre chýba.

Otázky na zakladateľa:
1. Ktoré koncepty chce v prvej verzii (odporúčanie: A a B, lebo využijú úvery a firmy, ktoré už v hre sú)?
2. Má byť poistenie k úveru povinné, alebo zľava na úroku pre poistených?
3. Kto oceňuje riziko: hráč ručne (ako dnes prirážky), alebo poistný matematik NPC za mzdu?

### 3.1 Rozhodnuté a naprogramované (23.12. 22:15)

Zakladateľ výber nechal na Claudovi („urob jak treba“). Zvolené koncepty A a B a investovanie rezerv; hodnoty zvolil Claude. Bez nových obrazoviek, všetko v `finance/InsuranceBook`.

- **A. Poistenie k úveru:** poistná suma domácnosti = dom + jej priemerný úver (dnes asi 24 + 20 tis. €). Keď majú domácnosti hypotéky, záujem o poistku je dvojnásobný (120 namiesto 60 pri bežnej cene).
- **B. Poistenie firiem:** poisťovňa poisťuje majetok firiem NPC (6 000 € na zamestnanca) v rovnakom podiele, aký má medzi domácnosťami. Firmy platia poistné a pri škode dostanú plnenie.
- **Rezervy:** 60 % peňazí poisťovne nesie každých 7 dní výnos dlhopisového fondu mesta (aj stratu), vyrovnáva sa s účtom burzy.
- **Kapitál:** poisťovňa smie poistiť 40-násobok imania (2,5 % poistných súm, asi dvojročné očakávané škody).
- Otázky 2 a 3: poistka k úveru nie je povinná pravidlom banky, je to vyšší záujem; riziko oceňuje majiteľ prirážkami ako doteraz.

Výsledok (4 seedy × 6 rokov): zisk po rokoch približne 7–16, 8–38, 53–60, 53–92, 140–180, 145–177 tis. €; poisťovňa rastie, kým nepoistí celé mesto (200 domácností). Neoverené: vplyv veľkej poisťovne na mzdy a úspory (simulácie mesta bežia bez poisťovne hráča). Koncepty C, D, E ostávajú návrhom.

## 4. Postup
1. Emisie dlhopisov + sporenie zo mzdy (jeden míľnik, mení ukladané dáta a jednu obrazovku investičnej spoločnosti).
2. Po rozhodnutí zakladateľa nové poistenia (samostatný míľnik).
