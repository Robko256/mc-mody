# Economy – burza a 5 fondov: koncept minimálnej verzie

Stav k 2026-12-21. **Celý koncept schválil Šimon 21.12.2026** (aj časti označené „Návrh“). Fáza 2 (podľa [17](17-prva-verzia.md)). **Len koncept, žiadny kód.** Kód až po zlúčení PR míľnikov 1–2. Nadväzuje na [07 burza](07-burza.md) a [14 investičná spoločnosť](14-investicna-spolocnost.md). Všetky čísla sú **testovacie** a budú v jednom konfiguračnom súbore.

## Dohodnuté (Šimon 21.12.2026)
- Burza: 8 NPC firiem v 4 sektoroch; skryté čísla zisk, dlh, stabilita.
- Cena = hodnota zo zisku + nálada s návratom k hodnote; prepočet raz za herný deň.
- Týždenný výkaz a dividenda; typy firiem stabilná / rastová / špekulatívna.
- Jednoduché udalosti sektorov s jednodňovým náznakom na mestskej nástenke.
- Všetky čísla v jednom konfiguračnom súbore.
- Fondy: len Šimonových 5 bežných fondov zo [14](14-investicna-spolocnost.md) (peňažný, dlhopisový, akciový, zmiešaný, realitný). Najviac 3 bežia na herných dátach, ostatné na NPC firmách z burzy. Herné fondy chránené proti manipulácii hráčom.
- Odložené: kvalita vedenia firiem, ročné obdobia, väzby medzi sektormi, klebety.

## Dohodnuté (Šimon 21.12.2026, 2. kolo)
- Rozdelenie fondov: herné dáta = peňažný, dlhopisový, zmiešaný; NPC firmy = akciový, realitný.
- **Akciový fond:** spoločnosť si sama vyberá, koľko firiem a ktoré do fondu dá. Len firmy obchodované na burze.
- **Realitný fond:** dočasne na sektore Stavby a sklady; plná verzia (budovy, pozemky) príde s Civilization.
- **Anomálie:** namiesto zmrazenia údajov prichádzajú reakcie trhu – hospodárske krízy a extrémne rasty. Nedajú sa predvídať.
- Názvy 8 firiem: zatiaľ pracovné.

## Návrh – na čom beží ktorý fond

| Fond | Beží na | Zdroj výnosu (raz za herný deň) | Riziko 1–7 |
|---|---|---|---|
| **Peňažný** | herné dáta | sadzba CB (denný podiel), nikdy neklesne | 1 |
| **Dlhopisový** | herné dáta | mestské dlhopisy: sadzba CB + prirážka mesta; prirážka podľa príjmov mesta z poplatkov (mestská banka, trhovisko). Firemná časť: dlhopisy 8 NPC firiem (kupón = sadzba + prirážka z dlhu/stability). Pomer mestá/firmy nastaví spoločnosť | 2–3 |
| **Zmiešaný** | herné dáta | dlhopisy (ako vyššie) + akcie (index burzy) + **suroviny = ceny surovín na mestskom trhu**, dno = výkupná cena CB. Prepínač „zaistenie“: bezpečná časť v peňažnom trhu | 3–5 |
| **Akciový** | NPC firmy | **vlastný výber spoločnosti:** koľko firiem (1–8) a ktoré, len firmy na burze; váhy rovnaké alebo podľa trhovej hodnoty; dividendy. Prepínač „kopíruj burzu“ = všetky firmy burzy. Svetová časť = jedno náhodné číslo za deň (už schválené). Riziko sa prepočíta podľa výberu (1 špekulatívna firma = 7, široký výber stabilných = 5) | 5–7 |
| **Realitný** | NPC firmy | sektor Stavby a sklady (2 firmy) + nájomný výnos = sadzba CB + prirážka. S Civilization sa prepne na skutočné budovy a pozemky | 4 |

Prečo takto: peňažný a dlhopisový sú prirodzene naviazané na sadzbu CB a mestá, ktoré už v hre sú (míľniky 1–2). Zmiešaný potrebuje suroviny a tie má len mestský trh. Akciový je priamo burza. Realitný nemá v Economy vlastné dáta (budovy prídu s Civilization), preto dočasne beží na stavebnom sektore burzy.

Výpočet hodnoty fondu (podiel): `hodnota_dnes = hodnota_včera × (1 + Σ váha_i × výnos_i) − denný podiel poplatku za správu`. Poplatky podľa schválenej štruktúry PARTNERS zo [14](14-investicna-spolocnost.md) (vstupný, správa, podiel z výnosu s high water mark, výstupný) – výšku určuje spoločnosť, hra dá len rozsah.

## Návrh – ochrana herných fondov proti manipulácii
Hráč by mohol napr. zaplaviť trh surovinou alebo nafúknuť poplatky mestskej banky prevodmi sám sebe. Preto:
1. **Priemer za viac dní:** každá herná zložka sa berie ako 7-dňový kĺzavý priemer, nie denná hodnota.
2. **Strop vplyvu:** jeden hráč alebo jeho firmy tvoria najviac 20 % objemu, ktorý sa do zložky započíta; zvyšok sa ignoruje. Prevody medzi vlastnými účtami a obchody pod minimom sa nepočítajú.
3. **Strop pohybu:** zložka sa za deň pohne najviac o ±3 % (suroviny), ±1 % (prirážka mesta).
4. **Dohľad CB:** ak jeden hráč opakovane narazí na strop vplyvu, CB to zapíše do verejného záznamu (nástenka); opakovanie = pokuta podľa [08](08-regulacia.md). Údaje sa **nezmrazujú** – veľké pohyby sú súčasťou hry (krízy a rasty nižšie).
5. Vlastník fondu ani správca nesmú obchodovať so zložkami vlastného fondu proti klientom (slepé párovanie z [07](07-burza.md) platí).

## Návrh – model burzy

### Firmy (8 firiem, 4 sektory)
| Sektor | Stabilná | Rastová / špekulatívna |
|---|---|---|
| Potraviny | Mlyny Zlatý klas | Rybárske cechy (rastová) |
| Baníctvo | Železné vrchy | Strieborná žila (špekulatívna) |
| Remeslá | Kováčsky cech | Tkáčovňa Modrá niť (rastová) |
| Stavby a sklady | Kamenársky dom | Prístavné sklady (špekulatívna) |

Názvy sú pracovné, dajú sa meniť v konfigurácii.

### Skryté čísla firmy
- **Zisk:** počíta sa denne zo základu firmy × (1 + vplyv udalosti sektora) + malý šum; šum je menší pri vyššej stabilite.
- **Dlh:** znižuje hodnotu akcie a zvyšuje kupón firemného dlhopisu. Pri strate rastie, pri zisku firma časť spláca.
- **Stabilita 0–100:** tlmí šum zisku aj nálady. Pod 20 = firma v ťažkostiach (dividenda 0, správa na nástenke). Krach NPC firmy v minimálnej verzii nie je.

Hráč vidí len to, čo by videl investor: cenu, graf, týždenný výkaz (zisk, dlh zaokrúhlene, dividenda) a typ firmy.

### Cena akcie (raz za herný deň)
- **Hodnota** = týždenný zisk na akciu × násobok typu − dlh na akciu. Mení sa **len pri týždennom výkaze** (raz za 7 dní).
- **Nálada** `m`: `m_dnes = m_včera × (1 − návrat) + šum_typu + vplyv udalosti + vplyv objednávok hráčov`.
- **Cena** = hodnota × (1 + m). Denný pohyb najviac ±10 %.
- Objednávky hráčov sa vykonajú za aktuálnu cenu s rozpätím (spread); ich vplyv na náladu má strop ±2 % za deň.

| Typ | Násobok | Šum nálady/deň | Návrat k hodnote/deň | Dividenda zo zisku |
|---|---|---|---|---|
| Stabilná | 12 | ±1 % | 25 % | 60 % |
| Rastová | 18 | ±2,5 % | 15 % | 20 % |
| Špekulatívna | 25 | ±5 % | 8 % | 0 % |

### Týždenný výkaz a dividenda
Raz za 7 herných dní: firma zverejní zisk za týždeň, dlh a dividendu; dividenda sa pripíše akcionárom priamo v účtovnej knihe (žiadne predmety). Hodnota akcie sa prepočíta z nového zisku.

### Udalosti sektorov
- Najviac 1 udalosť na sektor za 7 dní (šanca v konfigurácii).
- **Deň pred udalosťou** mestská nástenka ukáže náznak bez čísla (napr. „Rybári hlásia búrky pri pobreží.“). Smer je pravdivý, sila nie je známa.
- Udalosť zmení zisk firiem sektora o ±5–25 % na 3–7 dní a jednorazovo náladu.
- Príklady: neúroda / bohatá úroda (Potraviny), nová žila / zával (Baníctvo), veľká objednávka mesta / nedostatok dreva (Remeslá), stavebný rozmach / požiar skladu (Stavby a sklady).

### Výber firiem, keď ich bude na burze veľa (napr. 25+)
**Dohodnuté (Šimon 21.12.):** hlavný spôsob je výber pravidlom, napr. podľa výkonu. Ručný výber je len doplnok.
- **Výber pravidlom (predvolený):** spoločnosť nastaví pravidlo, NPC správca ho drží sám – sektor(y), typ (stabilná/rastová/špekulatívna), počet firiem (napr. top 5), zoradenie (podľa výkonu ceny za 7 / 28 dní, dividendy, hodnoty, rastu zisku), váhy rovnaké alebo podľa trhovej hodnoty. Zodpovedá schválenému „vlastník určí stratégiu, správca ju vykonáva“ ([14](14-investicna-spolocnost.md)). Keď firma pravidlo prestane spĺňať alebo príde nová, správca výber upraví pri týždennom prepočte.
- **Ručný výber (doplnok):** zoznam firiem s filtrom (sektor, typ), zoradením a stránkovaním; zaškrtnúť konkrétne firmy. Hotové voľby: celá burza, celý sektor, všetky stabilné.
- Výkon: 25 alebo 100 firiem je stále jeden dávkový prepočet za deň – nie je to problém.

### Hospodárske krízy a extrémne rasty
- Zriedkavá udalosť pre **celý trh** (všetky sektory aj herné zložky fondov): kríza alebo konjunktúra. Šanca napr. 1× za 60 herných dní (konfigurácia).
- **Bez náznaku** – nikdy nevieš. Nástenka ju oznámi až v deň, keď začne.
- Trvá 7–28 dní: zisky firiem −20 až −50 % (kríza) alebo +20 až +50 % (rast), nálada sa prepadne alebo vyletí, denný strop ceny ±10 % platí ďalej, takže pohyb ide postupne.
- Pri kríze firmy v ťažkostiach zrušia dividendu, rastie prirážka firemných dlhopisov; peňažný fond ostáva bezpečný.
- Strop vplyvu jedného hráča (bod 2 ochrany) platí aj počas krízy, aby ju hráč nemohol vyvolať umelo.

### Konfigurácia
Jeden súbor `config/realms_economy-burza.toml` (serverový): firmy (názov, sektor, typ, počet akcií, základ zisku, počiatočný dlh, stabilita), parametre typov (tabuľka vyššie), udalosti sektorov, krízy a rasty (šanca, sila, trvanie, texty náznakov), ochrana fondov (dni priemeru, stropy). Texty náznakov cez preklady `sk_sk`/`en_us`.

### Výkon
Celá burza aj 5 fondov = jeden dávkový prepočet raz za herný deň (8 firiem, desiatky čísel), výkaz raz za 7 dní, pri vypnutej hre nič. Žiadne entity ani načítané chunky.

## Otázky
Zodpovedané v 2. kole (vyššie). Ďalší krok: kód až po zlúčení PR míľnikov 1–2.
