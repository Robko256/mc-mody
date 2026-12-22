# 33 – Fáza 2, míľnik 3: firmy a trh

**Stav 22. 12. 2026: schválené zakladateľom a zlúčené do main (PR #20).** Zadanie a rozhodnutia zakladateľa sú v [32](32-zvysok-economy-navrh.md). Čísla sú v `realms_economy-obchod.toml`, ladia sa až v audite.

## Čo pribudlo
| Vec | V hre | Kód |
|---|---|---|
| Predajňa | blok **Pult predajne** (3×1), 1 firma môže mať viac pultov | `commerce/ShopBook`, `npc/Appeal` |
| Trhovisko hráča | blok **Brána trhoviska** (7×5), stánky do 24 blokov od nej | `commerce/PlaceBook` |
| Udalosti na trhu | nástenka, ceny, debny a vlajočky pri stánkoch | `commerce/MarketEvents` |
| Dodávka vopred | záložka „Vopred“ v každom stánku | `commerce/ForwardBook` |
| Zmluvný stôl | blok **Zmluvný stôl** (3×1) pre dvoch hráčov | `commerce/DealBook` |
| Výnos z fondov, strop 20 % | Burza, záložka portfólio | `invest/InvestMarket.payouts`, `CommerceState.FairPrice` |

## Ako si ľudia vyberajú
Domácnosť hodnotí šesť vecí: kvalita, dobré meno, tovar na sklade, blízkosť, reklama a cena. Váhy sa líšia podľa triedy a podiel na trhu sa delí podľa príťažlivosti, takže najlacnejší neberie všetko. NPC firmy počíta ten istý vzorec. Obrazovka ukazuje, čo sa stalo (kto prišiel, kto kúpil, čo hovorí), nikdy neradí meniť cenu.

- **Vyššia cena sa dá obhájiť.** Do polovice cesty medzi bežnou cenou a hranicou triedy cena neodrádza a lepšia firma má hranicu vyššie. Test `dearerButBetterShopEarnsMoreThanCheapOne`: dobrá pekáreň za 9 € zarobí viac než slabá za 6 €, hoci predá menej kusov. Pri rovnakej cene 8 € predá slabá firma výrazne menej.
- Meno rastie pomaly zo spokojných nákupov a padá rýchlo pri prázdnom pulte alebo slabej kvalite za vysokú cenu.
- Domácnosti nedostanú žiadne peniaze navyše. Čo minú u hráča, neminú u NPC firmy.
- Zákazníci pred pultom sú len obraz: je ich toľko, koľko ľudí včera prišlo, tovar v ruke má len ten, kto kúpil. Vo svete nevzniká žiadna postava.

## Pravidlá
- **Tovar na pulte patrí firme.** Po zbúraní pultu jej ostane a objaví sa pri ďalšom.
- **Dopĺňanie** z trhoviska funguje pre tovar, ktorý trh predáva, za bežnú cenu trhu.
- **Trhovisko:** objednávky sú v jednej knihe s mestom, poplatok dostane trhovisko, kde ich predajca zadal. Voľné stánky vlastníka si prenajmú mestské firmy, keď sa im to oplatí. Dlžník nájmu nepredáva, kým nezaplatí.
- **Udalosti:** 10 druhov, najviac 2 naraz, náznak na nástenke deň vopred. Menia zásobovanie a spotrebu, cena z toho vyplynie.
- **Dodávka vopred:** záloha 10 % z oboch strán leží na účte mesta. V deň dodania sa všetko vymení jedným zápisom, inak vinník príde o zálohu.
- **Zmluvný stôl:** jeden zápis pre obe strany. Zmena ponuky zruší obe pečate. Pred pečaťou je vidieť účet, dlh a posledný výsledok firmy.
- **Fondy:** denný zisk nad vložené peniaze príde do 3 herných hodín, alebo rastie ďalej. Strata sa najprv dorovná.
- **Strop 20 %:** čo jeden hráč zobchoduje nad 20 % objemu tovaru, sa do ceny pre fondy nepočíta. Opakovanie zverejní CB.

## Predpoklady (rozhodnuté bez zakladateľa, dajú sa zmeniť)
- Suroviny, vybavenie a reklama sú nastavenia predajne. Zručnosť predavačov vyplýva zo mzdy v registri firiem.
- Reklama sa zatiaľ platí mestu, od míľnika 4 vydavateľstvám.
- Na zmluvnom stole a vopred sa obchoduje len tovar z katalógu trhu. Banky, poisťovne, holdingy, živnosti a firmy na burze sa celé predať nedajú; akcie áno.
- Ponuka na zmluvnom stole ostane, aj keď hráč odíde. Kto nič neponúka, uvoľní miesto.
- Pomer sa v celej hre píše v %. Čísla strán („strana 1/2“) ostávajú.

- **Pre audit:** „Zisk“ na pulte neobsahuje hodnotu tovaru, ktorý hráč priniesol. Pekáreň s 3 predavačmi, ktorá predáva len chlieb kúpený na trhu za 5 €, je pri dnešných mzdách v strate; zarába na vlastnej výrobe alebo širšom sortimente.

## Uloženie
`realms_economy_commerce.dat` (stav bez peňazí, delený na kúsky ako v míľniku 2). Peniaze sú len v účtovnej knihe. Denná dávka má pevné poradie v `EconomyService.advance`.
