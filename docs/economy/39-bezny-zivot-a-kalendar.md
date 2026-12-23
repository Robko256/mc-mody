# 39 – Bežný život, kalendár a finančné firmy (23.12.2026)

Stav: **Návrh, nastavené a odsimulované** na vetve `claude/project-thread-hrynar` (PR 29). Zakladateľ 23.12. potvrdil výsledky druhého kola (docs 38) a zadal kontrolu cien, miezd a intervalov. Pravidlá: držať sa reality, žiadna cena pod 1 €.

## 1. Kalendár (hlavné zistenie)
Hra všade počíta v týždňoch: mzdy, výkazy, splátky, úroky a poistné sú „za 7 dní“. Úroky bánk boli od začiatku nastavené tak, že dávajú zmysel len pri krátkom roku: úver 0,7–0,8 % za týždeň je 5,6–6,4 % za 8 týždňov (silné ekonomiky majú 4,9 %), vklad 0,1–0,25 % za týždeň je 0,8–2 % (skutočnosť 1,6 %), cieľ inflácie 0,2 % za týždeň je 1,6 %. V prvom kole som fondy a akcie prepočítal na rok 364 dní. Tým sa rozišli s bankami: úver by stál 40 % ročne a akcie zarobili 15 %.

**Jeden kalendár pre celú hru:**
| Jednotka | Dĺžka | Hranie | Čo sa deje |
|---|---|---|---|
| Herný deň | 1 deň Minecraftu | 20 minút | nákupy, ceny, kurzy |
| Herný týždeň | 7 dní | 2 h 20 min | výplata, výkaz firmy, dividenda, splátka, poistné |
| Herný rok | 8 týždňov = 56 dní | necelých 19 hodín | všetky ročné percentá: úroky, výnosy fondov, poplatok za správu, ročné pásmo akcií |

Dĺžka roka je jedna hodnota v configu (`rate_days` v `realms_economy-burza.toml`). Akcie, fondy, dividendy, pásmo −25 až +40 % aj poplatok za správu sa rátajú z nej.

Dôsledok: investovanie je v čase hrania 6,5-krát rýchlejšie než v prvých dvoch kolách. Tvar výnosov ostal, len „rok“ trvá 19 hodín hrania namiesto 121.

## 2. Výsledky po prepočte na herný rok 56 dní (12 seedov × 6 rokov)
| Čo | Výnos za herný rok (medián, rozsah) | Roky v strate |
|---|---|---|
| Akcia zdravej firmy | +11,5 % (−32 až +57) | 28 % |
| z toho dividenda | 4,3 % | |
| Akciový fond | +8,7 % (−8 až +27) | 6 % |
| Zmiešaný fond | +5,8 % (−3 až +16) | 4 % |
| Realitný fond | +6,4 % (−4 až +16) | 12 % |
| Dlhopisový fond | +2,8 % (1,5 až 6) | 0 % |
| Peňažný fond | +0,8 % | 26 % (malé) |
| Akcionár, čo kupuje a predáva sám | +8,8 % (−9 až +13) | 16 % |
| Úver v banke | 5,6–6,4 % | |
| Vklad v banke | 0,8–2 % | |
| Krachy firiem | 0 z 576 firmo-rokov | |

Akcia zdravej firmy vyjde mimo pásma −25 až +40 % v 26 z 523 prípadov (5 %), najmä keď firma počas roka upadne do ťažkostí alebo vyplatí veľkú dividendu.

Predajne (zisk za herný rok):
| Predajňa | Zisk | K platu |
|---|---|---|
| Pekáreň dobrá, vlastný tovar | 28 000 € | 6 platov robotníka (4 480 € ročne) |
| Pekáreň slabá, vlastný tovar | 19 000 € | 4 platy |
| Pekáreň dobrá, tovar z veľkoobchodu | 3 300 € | necelý plat robotníka |
| Pekáreň slabá, tovar z veľkoobchodu | 2 200 € | pol platu |
| 100 000 € v akciovom fonde | 8 700 € | 2 platy |

## 3. Ceny a mzdy
- Mzdy 80 / 150 / 400 € za deň (robotník, vyučený, majster) ostávajú. Robotník zarobí 560 € týždenne a 4 480 € za herný rok.
- Trh mesta: pšenica 2 €, chlieb 8 €, mrkva a zemiaky 2 €, drevo 4 €, kameň 1 €, tehly 8 €, sklo 3 €, železo 12 €, uhlie 3 €, vlna 5 €, koža 10 €, smaragd 50 €, výkup diamantu 40 €. Pomery medzi tovarmi sedia (chlieb z troch pšeníc a práce). Trh, mestské firmy aj predajne majú dno 1 € a ceny v celých eurách; veľkoobchodná cena sa zaokrúhľuje nahor na celé euro.
- Chlieb stojí desatinu dennej mzdy robotníka. V skutočnosti je to asi 3 %. Je to zámerne: nižšie by ceny lacných vecí spadli pod 1 €.
- Poplatky a imania sa nemenili (register 150, s.r.o. 5 000, a.s. 25 000, burza 10 000, terminál 300, karta 10, pult 10 € denne + 10 % z tržby).

## 4. Domácnosti a kolobeh
- Úspory nad dve týždenné mzdy domácnosti míňajú rýchlejšie (`wealthSpendBps` 70–280). V 6 rokoch simulácie neskrachovala žiadna firma. Silnejšie nastavenie (rezerva jeden týždeň) zdvihlo zamestnanosť chudobných z asi 85 na 105 zo 120 domácností, ale banky pri ňom potrebovali núdzový úver centrálnej banky, preto ostalo miernejšie.
- Nesedí s realitou: najviac úspor držia chudobné domácnosti (v skúšobných behoch 250–300 tis. €), bohaté majú málo (asi 15 tis. €). Bohatstvo v meste držia magnáti (asi 180 tis. €). Zisky firiem sú voči mzdám nízke, preto bohaté domácnosti žijú z podstaty. Oprava znamená zdvihnúť marže firiem alebo znížiť potreby bohatých; treba ju robiť spolu s novým kolom akcií, lebo mení zisky.
- Dobrá pekáreň, ktorej majiteľ zisk len drží, zníži úspory domácností z 250 na 138 tis. € za 364 dní. Bez odvodu alebo míňania hráča to ostáva.

## 5. Finančné firmy hráča (simulácia 6 herných rokov, predvolené nastavenia, bez iných hráčov)
| Firma | Vložené | Zisk za herný rok | Poznámka |
|---|---|---|---|
| Banka (2 pobočky, 4 bankomaty) | 550 000 € | prvý rok asi 60 000 €, potom 0–10 000 € (spolu 2,6 % ročne) | Mesto má v obehu 580 tis. €. Banka s imaním 500 tis. € nemá komu požičať. |
| Poisťovňa | 165 000 € | 3–5 % ročne | Poistné 1 % hodnoty domu týždenne (8 % ročne) je mnohonásobok skutočnosti, škody sú však tiež časté (3 % domov týždenne). |
| Investičná spoločnosť (5 fondov) | 55 000 € | 0,3–0,4 % ročne | Domácnosti majú vo fondoch hráča len 12–14 tis. €. Firma žije z peňazí iných hráčov. |

Body 1, 3 a 4 sú od štvrtého kola urobené inak: imanie sa ráta z peňazí mesta, pozri `40-navrh-mzdy-a-ceny.md` bod 6.

Návrhy:
1. **Imanie banky podľa mierky mesta**: 150 000 € + licencia 15 000 € (dnes 500 000 + 50 000). Rozhoduje zakladateľ (sumu 500 000 schválil 21.12.).
2. Investičná spoločnosť: imanie 25 000 € + licencia 2 500 €, alebo viac úspor domácností vo fondoch (súvisí s rozdelením bohatstva v bode 4).
3. Poistenie: znížiť poistné aj počet škôd na štvrtinu (2 % hodnoty ročne), výsledok poisťovne ostane.
4. Na obrazovkách ukazovať úroky aj ročne („0,7 % za týždeň = 5,6 % ročne“), lebo ľudia poznajú ročné sadzby.

## 6. Čo sa nepodarilo odsimulovať
Private equity, hedge fond, infraštruktúra, dlhopisy, nebankovka, noviny, magnáti a prevzatia závisia od rozhodnutí hráča (diagnóza firmy, kedy kúpiť, čo napísať). Skontroloval som len, že ich lehoty sedia s rokom 56 dní: private equity trvá 56 dní (rok), audit platí 56 dní, kupón dlhopisu je raz za 28 dní (polrok), poplatok z výnosu hedge fondu 10 % a infraštruktúry 15 %, pôžička od magnáta 10 % na 14 dní. Ich výnosnosť overí až hranie alebo napísané stratégie. Neoverené ostáva aj skutočná hra, viac hráčov a Mac.

## 7. Zmeny v kóde
- `InvestRules.rateDays` je dĺžka herného roka (56); odvodzuje sa z nej poplatok za správu, rast, pásmo, násobok zisku a veľkosť denných výkyvov.
- `NpcRules.wealthSpendBps`, `reserveWeeks` (config `household_reserve_weeks`).
- `BalanceSimTest` meria roky po 56 dňoch (6 rokov), predajne 364 dní prepočítaných na rok. Nový `InstitutionSimTest` (banka, poisťovňa, investičná spoločnosť).
