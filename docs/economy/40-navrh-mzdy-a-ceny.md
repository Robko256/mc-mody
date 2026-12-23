# 40 – Mzdy a ceny podľa trhu práce (23.12.2026)

Stav: **Dohodnuté a naprogramované.** Zakladateľ schválil celý návrh 23.12. („Áno, celý návrh“). Čísla zvolil Claude a overil simuláciou; skutočný stav kódu je v bode 7, body 1–6 sú pôvodný návrh.

Zadanie zakladateľa (23.12.): tri pevné mzdy podľa triedy sú nefér a povrchné; chudobný človek so vzdelaním, ktorý nenájde prácu, musí byť možný. Ak tovar nejde zlacniť pod 1 €, majú stúpnuť mzdy. Nič nesmie byť nastavené pevne: v novom meste sa všetko vyvíja od ekonomiky a vplyvov, inak by všetci išli do bohatého mesta.

## 1. Čo je dnes zle
- Domácnosť má triedu (chudobná, stredná, bohatá) a trieda určuje mzdu 80, 150 alebo 400 € za deň. Majetok, vzdelanie a práca sú tak jedna vec.
- Mzdy sa nehýbu. Nezamestnanosť, ceny ani úspech firiem na ne nevplývajú.
- Chlieb stojí desatinu dennej mzdy robotníka, v skutočnosti asi 3 %.
- Poplatky a imania sú pevné sumy bez ohľadu na to, aké je mesto bohaté.

## 2. Návrh v piatich pravidlách
1. **Človek má vzdelanie, nie triedu.** Štyri stupne: bez vzdelania, vyučený, majster, odborník. Trieda (chudobný, stredný, bohatý) sa počíta z majetku a príjmu a mení sa. Vyučený bez práce je chudobný, robotník, ktorý šetril a kúpil akcie, môže zbohatnúť.
2. **Mzda = základná mzda mesta × stupeň × odvetvie × firma.**
   - Základná mzda mesta sa mení raz za týždeň: keď je málo voľných ľudí, rastie; keď je veľa nezamestnaných, klesá; ceny ju ťahajú s oneskorením.
   - Stupeň: 1 / 1,6 / 2,5 / 4.
   - Odvetvie: do ±20 % (baňa viac, služby menej).
   - Firma môže priplatiť (dostane lepších ľudí, menej odchodov) alebo platiť pod trhom (ľudia odchádzajú).
3. **Práca sa hľadá.** Na každom stupni sú voľní ľudia. Kto nenájde prácu na svojom stupni, vezme horšiu za nižšiu mzdu alebo čaká a žije z úspor a podpory mesta. Mesto platí podporu z nájmov a poplatkov.
4. **Vzdelanie dáva mesto.** Škola a univerzita určujú, koľko ľudí ročne postúpi o stupeň. Bez nich má mesto lacnú prácu a málo majstrov. Sem patrí aj finančná gramotnosť (koľko ľudí investuje).
5. **Ceny idú za mzdami.** Cena = mzdy + suroviny + nájom + marža. Keď mzdy rastú, ceny ich s oneskorením dobehnú a centrálna banka reaguje sadzbou.

## 3. Úroveň miezd a cien
- Základná mzda mesta na začiatku **240 € za deň** (dnes 80). Tovar hráčov ostáva: chlieb 8 €, pšenica 2 €, železo 12 €. Chlieb bude 3 % dennej mzdy ako v skutočnosti a nič nepôjde pod 1 €.
- Všetky sumy mestskej ekonomiky sa zdvihnú v rovnakom pomere (úspory, kapitál firiem a bánk), aby sa nezmenili pomery, ktoré sú už vyladené (výnosy, krachy, kolobeh).
- **Pevné sumy sa vyjadria v násobkoch týždennej základnej mzdy mesta**: zápis firmy, licencie, imanie s.r.o. a a.s., terminál, nájom pultu, reklama, vybavenie. V chudobnom meste budú lacnejšie, v bohatom drahšie. Imanie finančných firiem sa už ráta z úspor domácností mesta (bod 6).

## 4. Čo uvidí hráč
- Pri prijímaní človeka vyberie stupeň a uvidí bežnú mzdu v meste pre ten stupeň a odvetvie. Môže ponúknuť viac alebo menej.
- Na nástenke mesta: základná mzda, nezamestnanosť podľa stupňov, koľko ľudí študuje.
- Mesto s dobrou školou, bankami a obchodom má vyššie mzdy aj ceny. Je to výsledok hospodárenia, nie nastavenie.

## 5. Rozsah práce
Je to jeden veľký míľnik: prepis domácností v mestskej ekonomike (dnes 12 skupín podľa triedy a povahy), trh práce, podpora, vzdelanie ako číslo mesta (budovy až s Civilization a Governance), prepočet pevných súm, obrazovka zamestnancov, nové kolo simulácií všetkých čísel. Výnosy akcií a fondov, ktoré zakladateľ potvrdil, sa po zmene overia znova.

## 6. Už urobené v tomto kole (v kóde)
- **Imanie podľa mesta.** Banka potrebuje polovicu úspor domácností mesta, poisťovňa 16 %, investičná spoločnosť 8 %, nikdy nie menej než a.s. (25 000 €). Licencia je desatina imania. Peniaze hráčov sa do toho nerátajú, aby si hráč vlastným vkladom nezdvihol latku. Pri dnešnom meste (úspory domácností 250–450 tis. €) je to banka 125–225 tis. €, poisťovňa 40–72 tis. €, investičná spoločnosť 25–36 tis. €. V meste s úsporami 1 mil. € je banka 500 000 €. Nastavenie `bank_capital_city_bps`, `insurer_capital_city_bps`, `investment_capital_city_bps`, `license_capital_bps`; nula vráti pevné sumy.
- **Ročný úrok** na obrazovke mesta a pri žiadosti o úver (týždenný úrok × 8 týždňov).
- **Poistné** 0,25 % hodnoty týždenne (2 % ročne) namiesto 1 %, škody domácností štyrikrát zriedkavejšie. Poisťovňa hráča potom zarobí asi 2 500 € ročne, čo je pri novom imaní 40–72 tis. € asi 3–6 %.

## 7. Ako je to naprogramované (23.12.)
**Dohodnuté (schválil zakladateľ):** vzdelanie namiesto triedy, trh práce, základná mzda 240 €, pevné sumy v násobkoch mzdy mesta.

**Čísla (zvolil Claude, všetky v configu `realms_economy-npc.toml`, sekcie `households` a `labor`):**
- Domácnosti podľa vzdelania: 100 bez vzdelania, 68 vyučených, 25 majstrov, 7 odborníkov; každý stupeň má 4 povahy (16 skupín).
- Mzda = základná mzda mesta × stupeň (1 / 1,6 / 2,5 / 4) × odvetvie (potraviny 0,9; bane 1,2; remeslá 1,0; stavby 1,05). Na začiatku 240 / 384 / 600 / 960 € za deň.
- Základná mzda sa mení raz za 7 dní: prirodzená nezamestnanosť 6 %, za každý bod pod ňou +0,1 % (nad ňou −0,1 %), najviac ±1 % týždenne, plus 20 % zmeny cien. V simulácii rastie asi o 1,5–2 % za herný rok.
- Práca: človek najprv hľadá miesto svojho stupňa, potom voľné nižšie (za nižšiu mzdu). Firmy hráčov majú pri obsadzovaní prednosť. Kto ostane bez práce, dostane podporu mesta 30 % základnej mzdy, kým má mesto v pokladnici peniaze.
- Hráč: pri prijímaní vyberie stupeň kliknutím; obrazovka ukáže bežnú mzdu a počet voľných ľudí. Keď voľní nie sú, prídu len za mzdu aspoň 110 % bežnej. Pri mzde pod 85 % bežnej odíde každý týždeň štvrtina ľudí. Vzdelanejší predavači obslúžia viac (40 / 70 / 90 / 100 % zručnosti).
- Trieda (chudobná, stredná, bohatá) sa počíta raz za 7 dní z príjmu a úspor: hranice 1,4- a 3,5-násobok základnej mzdy, vždy je aspoň jedna skupina chudobná a jedna bohatá.
- Vzdelávanie: mesto má čísla školy a univerzity 0–100 (zatiaľ ich mení len operátor pečaťou, budovy prídu neskôr). Určujú cieľové rozdelenie vzdelania; ľudia postupujú 2 % rozdielu týždenne. Finančná gramotnosť = 50 % + 0,5 % za bod školy + 0,75 % za bod univerzity; násobí, koľko domácnosti investujú (pri 40/40 je to 100 %).
- **Cenová hladina mesta** = základná mzda / 80. Ňou sa násobia všetky pevné sumy z configu (zápis firmy, licencie, imania, nájmy, poplatky, poistné sumy, limity úverov, výkupné ceny CB). Na začiatku ×3: zápis firmy 450 €, s.r.o. 15 000 €, a.s. 75 000 €, diamant vo výkupe 120 €. Keď mzdy v meste rastú, sumy rastú s nimi. Čitateľská cena novín a ceny tovaru hráčov sa nenásobia.
- NPC ekonomika je asi 4× väčšia (úspory, kapitál firiem a bánk), jednotky tovaru v predajniach sú menšie, takže chlieb ostal 8–9 € (asi 3,5 % dennej mzdy robotníka).
- Imanie finančných firiem: banka 35 %, poisťovňa 12 %, investičná spoločnosť 6 % úspor domácností mesta (asi 410 / 140 / 83 tis. €), licencia 10 % imania.
- Mýto na stavbách infraštruktúry 60 / 120 / 180 €.
- NPC firma bez úveru mení banku len pri rozdiele úrokov aspoň 0,15 %, inak by Mestská banka prišla o vklady firiem a potrebovala záchranu CB.

**Overené simuláciou (12 svetov × 6 herných rokov, ročne):** akcia zdravej firmy medián +13 % (−34 až +58, 28 % stratových rokov), dividenda 5 %, akciový fond +11 % (−4 až +27), zmiešaný +5 % (−3 až +17), realitný +5 %, dlhopisový 2,8 %, peňažný 0,9 %. Pekáreň z imania 30 000 €: dobrá s vlastným tovarom +88 %, slabá +60 %, dobrá z veľkoobchodu +22 %, slabá +6 %. Poisťovňa hráča 5,5–8,6 % ročne, investičná spoločnosť 1,9 %, banka 1,1–1,3 %.

## 8. Finančný sektor a trh práce (šieste kolo, 23.12.)

Zadanie zakladateľa: banka, poisťovňa a investičná spoločnosť majú zarábať najviac; všetko prerátať mzdou; bežná nezamestnanosť. Hodnoty zvolil Claude, zakladateľ ich ešte nepotvrdil.

- **Úvery domácností.** 85 % úspor domácností na začiatku vzniká ako úvery bánk (hypotéky), nie ako emisia CB. Domácnosti z nich platia úrok každých 7 dní, úver rastie s mzdou mesta a za lacnejšou bankou sa presúva po 20 % týždenne (`household_loan_bps`, `household_loan_step_bps`). Pri krachu banky prejdú na nástupcu.
- **Úroky z úverov** Mestská 115, Kupecká 105 bps za 7 dní (ročne asi 9 %), šablóny banky hráča 125 / 110 / 95.
- **Imanie** banky / poisťovne / investičnej = 12 / 5 / 2 % úspor domácností mesta, najmenej zákonné minimum právnej formy (a.s., a.s., s.r.o.). NPC banky vyplácajú vlastníkom zisk nad 110 % cieľového imania.
- **Poisťovňa** smie poistiť 30-násobok imania, záujem klientov je vyšší.
- **Trh práce.** 3 % ľudí je vždy medzi dvoma miestami (`frictional_bps`), NPC firmy ich neobsadia a hráč ich môže najať. Prirodzená nezamestnanosť 8 %.
- **Sumy v kóde** sledujú mzdu mesta cez `PriceLevel.live` (poistná suma domu, plat manažéra holdingu, pakt s magnátom, previerka private equity, limity nebankovky a jej klienti, najmenší dlhopis, strop fondu, rezerva burzy) a cez `PriceLevel.of` (zmena právnej formy, bezpečnostná schránka CB). Stavby podnikov majú cenu podľa mzdy mesta.

Výsledky za herný rok (4 seedy × 6 rokov): banka hráča asi 20 % z imania (27–36 tis. € od tretieho roka, prvý rok 8 tis.), poisťovňa 25–32 % (30–45 tis. €, prvý rok okolo nuly), investičná spoločnosť 8 % (asi 2 tis. €). Dobrá pekáreň zarobí 25 tis. €. Nezamestnanosť 3–13 %, mzda 215–240 €. Akcie a fondy ostali pri potvrdených hodnotách (zdravá akcia medián +11 %, akciový fond +10, zmiešaný +5, realitný +4).

## 9. Banka prvá, investície druhé, poistenie tretie (siedme kolo, 23.12. večer)

Zadanie zakladateľa: banka má zarábať viac, aj na vkladoch a poplatkoch; NPC si majú brať úvery a nedržať úspory doma; poradie zisku banka, investície, poistenie. Podklad z reality: veľká banka má asi polovicu výnosov z čistého úroku a zvyšok z poplatkov, návratnosť vlastného imania okolo 17 %; správa majetku potrebuje málo imania a má návratnosť najvyššiu (JPMorgan 2025: banka spolu 17 %, správa majetku 40 %). Hodnoty zvolil Claude.

- **Domácnosti si požičiavajú viac:** úvery narastú na 160 % počiatočných (`household_loan_target_bps`) a ďalej rastú s mzdou. Nové peniaze idú do obehu, mzda sa drží na 240–260 €.
- **Domácnosti viac investujú:** vo fondoch držia 25 / 55 / 80 % majetku podľa vzdelania (predtým 10 / 35 / 60), fondom mesta dôverujú len o polovicu viac ako fondom hráča. Viac už nie: pri 40 / 70 / 90 % prestali míňať a mzda klesla na 180 € (deflácia).
- **Poplatok za správu podľa typu fondu:** peňažný 0,3 %, dlhopisový 0,8 %, zmiešaný 1,5 %, akciový 2 %, realitný 1,8 % ročne (predtým všade 1 %).
- **Účet vo vyváženej banke** stojí 30 € za 7 dní (predtým 15).
- **Imanie investičnej spoločnosti** 3 % úspor domácností (predtým 2 %). **Poisťovňa** smie poistiť 15-násobok imania.

Výsledky za herný rok (4 seedy × 6 rokov, od tretieho roka):

| Podnik | Zisk | Z imania | Z čoho |
|---|---|---|---|
| Banka | 45–55 tis. € | 27 % | úroky 32 tis., poplatky 9 tis. |
| Investičná spoločnosť | 6–8 tis. € | 17–18 % | spravuje asi 500 tis. € |
| Poisťovňa | 6–24 tis. € | 11–18 % | kolíše podľa škôd |

Akcie a fondy: zdravá akcia medián +12,9 %, akciový fond +9,4, zmiešaný +4,8, realitný +4,8, dlhopisový 3,1, peňažný 1,9. Dobrá pekáreň 26 tis. €. Nezamestnanosť 3–10 %.

## 10. Väčší finančný trh a podiel bez stropu (ôsme kolo, 23.12. večer)

Zadanie zakladateľa: stále málo; pri správnom riadení nesmie mať žiadny z podnikov taký strop. Hodnoty zvolil Claude.

- **Úvery domácností 260 % počiatočných** (`household_loan_target_bps` 26 000), spolu asi 4 mil. €, čo je približne ročný príjem domácností. Pri 320 % sa trh práce prehrial (nezamestnanosť trvalo 3 %, mzda +4 % ročne).
- **Vo fondoch 40 / 70 / 90 % majetku** podľa vzdelania. S väčším úverom to už defláciu nerobí.
- **Podiel banky na trhu rastie s treťou mocninou kvality ponuky** (predtým druhou). Jasne lepšia banka berie výrazne viac klientov.
- Peniaze, ktoré prídu fondu private equity po rozpustení, sa rozdelia podielnikom (oprava).

Výsledky za herný rok (4 seedy × 6 rokov, od tretieho roka):

| Podnik | Zisk | Z imania |
|---|---|---|
| Banka s dvojnásobnou sieťou | 135–165 tis. € | 70 % |
| Banka, bežná sieť | 80–90 tis. € | 40 % |
| Investičná spoločnosť | 14–22 tis. € | 32–37 % |
| Poisťovňa | 10–33 tis. € | 10–23 % |

Mzda 253 → 276 € za 10 rokov, nezamestnanosť 3–10 %. Zdravá akcia medián +15,7 % (22 % stratových rokov), akciový fond +13,2, zmiešaný +5,2.

## 11. Firemné úvery a rast bez stropu (deviate kolo, 23.12. večer)

Zakladateľ na karte zvolil „Body 2 až 4 hneď“: firemné úvery, lepší berie viac aj pri fondoch a poisťovni, reinvestovaný zisk zväčšuje podnik. Hodnoty zvolil Claude.

- **Prevádzkový úver firiem.** Zdravá firma NPC drží v banke úverový rámec na 14 dní miezd (`firm_credit_days`) a nespláca ho, kým sa jej darí; peniaze z neho ležia na jej účte v tej istej banke. Keď sa firme prestane dariť, rámec spláca ako bežný úver. Banka zarába na úroku a drží vklad.
- **Banky NPC majú rovnaký úrok z úveru** (110 bps za 7 dní), líšia sa úrokom z vkladu, sieťou a povesťou. Pri rozdiele úrokov zadlžené domácnosti aj firmy utiekli k lacnejšej a Mestská banka prišla o rezervy. Hráč sa presadí cenou: úver o 10 bps lacnejší mu privedie väčšinu firiem.
- **Banka požičia domácnostiam len do výšky rezerv** (rovnaké pravidlo ako pri firmách).
- **Podiel banky** ostal na druhej mocnine ponuky; tretia mocnina z ôsmeho kola rozbíjala banky NPC.
- **Poisťovňa:** záujem domácností rastie s odmocninou jej majetku, strop je počet domácností mesta (predtým pevne 60 pri bežnej cene a najviac 200).
- **Fondy:** fond spoločnosti, ktorý tri roky funguje bez straty, získa dôveru nad rámec Mestskej investičnej (120 bps do skóre).

Výsledky za herný rok (4 seedy × 6 rokov, od tretieho roka):

| Podnik | Zisk | Z imania |
|---|---|---|
| Banka dobre riadená (dvojnásobná sieť, úver o 10 bps lacnejší) | 265–290 tis. € | 140 % |
| Banka s predvolenými nastaveniami | 73–85 tis. € | 37 % |
| Investičná spoločnosť | 15–25 tis. € | 37–40 % |
| Poisťovňa | 11–36 tis. € | 13–30 % |

Mzda 245–260 €, nezamestnanosť 3–10 % (často 3 %, trh práce je napätý). Zdravá akcia medián +10,9 % (31 % stratových rokov), akciový fond +10,2, zmiešaný +6,0, realitný +5,3, dlhopisový 4,6. Dobrá pekáreň 34 tis. €.

**Otvorené:**
- Investičná spoločnosť a poisťovňa sú v eurách blízko seba; v dobrom roku poisťovňa investičnú predbehne. Obe rastú pomaly, lebo ich strop je počet a majetok domácností mesta (mesto nerastie).
- Držiteľ všetkých akcií nemal v simulácii stratový rok (medián +14,8 %).
- Mýta a náklady infraštruktúry a šablóny produktov banky ostávajú pevné (menia sa uprostred projektu ťažko).
- Mzda v prvom roku klesne z 240 na asi 220 € a potom sa vráti.
- Škola a univerzita nemajú budovu ani cenu; sú to len čísla mesta.
- Staré svety sa nenačítajú a `config/realms_economy-*.toml` treba zmazať.
