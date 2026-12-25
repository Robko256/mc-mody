# 50 – Spoločný človek (myseľ NPC)

Zadanie zakladateľa 25. 12.: prepracovať NPC tak, aby boli pripravené na Elitu (`docs/elite/01`, kap. 6 a 12). Obyvateľ osady, politik a mešťan boli tri nespojené veci bez povahy a pamäti. Teraz je každý z nich jeden človek so stálym ID.

## Dohodnuté (zadanie a koncept Elity)
- 12 emócií: hnev, strach, smútok, frustrácia, závisť, ambície, spokojnosť, dôvera, lojalita, pomsta, nespravodlivosť, náklonnosť.
- Emóciu možno vnútiť, zosilniť, potlačiť, určiť jej trvanie a cieľ; má skutočné následky.
- Ponuku moci môže človek prijať, odmietnuť, váhať alebo vyjednávať. Po premene už neodmieta.
- Bez generatívnej AI: rozhodujú pravidlá a každá odpoveď má dôvody.

## Ako to funguje
- **Povaha** (7 čŕt v %) vyplýva z ID človeka, je vrodená a rovnaká vo všetkých modoch. Uloží sa len prepísaná (bytosti Esencie).
- **Emócie** slabnú samy podľa polčasu, počíta sa to až pri čítaní. Vnútená drží do určeného dňa, prebije prirodzenú (nula ju potlačí) a potom doznieva.
- **Spomienky** (najviac 12), drobné vyblednú za rok. Vie sa ich zabudnúť, prepísať a zmazať tie z obdobia ovládnutia.
- **Vzťahy** (najviac 12): dôvera a náklonnosť −100 až 100 % k ľuďom aj hráčom.
- **Udalosti** (`Happening`): strata a získanie práce, nevyplatená mzda, hlad, domov, svadba, dieťa, smrť blízkeho, choroba, úrad, škandál, priateľstvo, hádka, rozhovor, ponuka moci. Silu upraví povaha.
- **Následky:** osada – spokojnosť (dôvod „Čo má na srdci“, prirodzene najviac ±5, vnútene ±25) a výkon (prirodzene najviac ±5 %, vnútene −30 až +20 %); štát – oddanosť, poctivosť a pevná ruka politika, teda hlasovanie; magnát – vzťah k hráčovi najviac ±3 denne.
- **Kto je v adresári (`Folk`)**: všetci obyvatelia osád; 48 stálych mešťanov (3 z každej skupiny domácností), ktorých stretneš v budovách; magnáti; všetci politici, sudcovia, guvernéri, hlavy rodov a uchádzači. Nové úrady dostávajú prednostne skutoční dospelí z územia štátu a mešťania najstaršieho štátu. Keď taký človek zomrie alebo odíde, nastúpi zástupca.
- **Karta človeka**: klik na návštevníka budovy, cudzieho obyvateľa, tlačidlo „Povaha a city“ v osade, meno v úradoch štátu. Rozhovor raz denne zvyšuje dôveru; od 20 % človek povie, čo zažil. Kto má dar vidieť dovnútra, vidí všetko.

## Pre ďalšie mody (`sk.realms.economy.mind`)
| Potreba | Volanie |
|---|---|
| nájsť človeka, hľadať podľa mena, miesta, úlohy, emócie, majetku, vplyvu | `Folk.find/where/of/search` |
| prečítať myseľ | `Minds.of(server, id)` → `level`, `felt`, `trait`, `tie`, `memories` |
| niečo sa mu stalo | `Minds.happen(...)`, vlastná príčina cez `Minds.edit(...).feel/remember/bond` |
| vnútiť, potlačiť, zrušiť emóciu | `Minds.impose(..., level, about, who, days)`, `Minds.release` |
| ponuka moci | `Minds.consider` (nanečisto), `Minds.offer`; dôvody v `Offer.Answer.reasons` |
| premena | `Minds.bind(..., master, power, freedom)`, `unbind`, `obeys` |
| príkaz viazanému človeku (veľkňaz, služobník) | `Minds.order(..., master, order, detail)`; vykoná ho mod, ktorému príkaz patrí (`MindEvent.ORDERED`) |
| pamäť | `Mind.forget(id alebo 0)`, `Mind.alter` |
| kto vidí dovnútra | `Minds.addSight(predikát)` |
| zánik, premena, vnútená emócia | udalosť `MindEvent` (GONE, BOUND, FREED, SWAYED, ORDERED) |

Vnútená lojalita, dôvera, náklonnosť alebo strach voči ponúkajúcemu aspoň 80 % vedie vždy k prijatiu.

## Návrh (moje predpoklady, zakladateľ môže zmeniť)
- Čísla: polčasy, sila udalostí, hranice prijatia (20 bodov áno, od −15 váha).
- Mešťania nestarnú a neumierajú; ich emócie zatiaľ nemenia peniaze skupín domácností.
- Ovládnutý politik zatiaľ hlasuje podľa emócií; príkaz priamo pri hlasovaní dorobí Autorita.
- Ovládanie emócií v okne zakladateľa patrí modu Elite.

## Výkon
Žiadny výpočet každý tik ani načítanie chunkov. Raz za deň: udalosti v osade, jedno stretnutie pre štvrtinu dospelých, 48 mešťanov, politici. Uloženie `realms_economy:minds` (JSON po kúskoch).

Testy: `MindTest`, GameTesty `mind_*`, `civ_mind`, `gov_people`. Snímky: `REVIEW_SCENE=clovek tools/review/capture.sh civilization sk_sk`.
