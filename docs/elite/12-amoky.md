# Elite 12 – Amoky Argosa (3. časť prerábky, 26. 12. 2026)

Sedemnásť amokov nahradilo pätnásť sentimonštier (`08-pav-a-mora.md`, časť o sentimonštrách už neplatí). Mená, pravidlá a podoby schválil zakladateľ 25.–26. 12.; čísla sú návrh.

## Dohodnuté
- Pierko vojde do **veci, ktorú drží v ruke**. Velí ten, kto má predmet **v batohu**, držať ho nemusí. Argos velí vždy.
- Zmizne len na jeho príkaz. Slabina amoka zastaví, kým ho nezobudí.
- Red Moon a Devourer majú vlastné svety. Red Moon predmet nepotrebuje, sprevádza ho.
- Z každého druhu žije naraz jeden.

| Amok | Čo robí | Údel (každý deň) | Slabina |
|---|---|---|---|
| Red Moon | Sprevádza ťa. Na lusknutie narastie nad mestom a všetkých pod holým nebom vezme na mesiac, kde prichádzajú o rozum. | Každú noc vezme štyroch ľudí. Podržané lusknutie ich vymaže, akoby nikdy neboli. | Nemá. |
| Sentidouble | Vezme si podobu, meno aj dom človeka. Pravý zatiaľ spí v kukle. | Každý deň upevní oddanosť k tebe a donesie jedno tajomstvo. | Rozbitá kukla prebudí pravého a prezradí ho. |
| Devourer | Zje človeka a nosí ho v bruchu, na ukázanom mieste ohlodá dom. | Každý deň zje jedného. Kto je v bruchu sedem dní, je preč. | Pierko má v bruchu. Vojde sa tam v zakrádaní cez papuľu. |
| Muse | Namaľuje portrét. Kto je na plátne, za sedem dní zo sveta vybledne a ty cez plátno za ním prejdeš. | Každý deň namaľuje ďalšieho. | Portrét vrátený do rúk tomu, kto je na ňom. |
| Idol | Ľudia okolo začnú nosiť jej tvár. Každá kópia jej pridáva silu. | Každý deň pribudnú kópie a s nimi peniaze pre teba. | Deň bez jediného pohľadu na ňu. |
| Saint | Odpustí ľuďom všetko zlé. Ostanú jej dlžní jeden cit, ktorý si vyberieš ty. | Každý deň odpustí ďalším. | Dar, za ktorý nič nechceš. |
| Midas | Dotykom premení človeka na zlatú sochu. | Kým sochy stoja, úspory mesta tečú tebe. | Vedro vody na sochu. |
| Widow | Privedie smútiacim ich mŕtvych. Dajú jej za to vernosť. Armádu Nekromanta odvolá. | Každý deň obíde ďalších smútiacich. | Zbohom povedané nahlas pri nej. |
| Slayer | Vyzve na súboj. Kto prehrá, zomrie. Kto vyhrá, zbroj oblečie a už mu nepatrí ruka. | Každý deň vyzve jedného, najradšej prchkého. | Prilba strhnutá prázdnou rukou. |
| Lodger | Nasťahuje sa k človeku s jedným kufrom. Za päť dní je dom jeho. | Keď jeden dom získa, ide do ďalšieho. | Kufor vyhodený z domu skôr, než prejde päť dní. |
| Theatre | Narastie na javisko, opona sa zdvihne a dvaja skutoční ľudia odohrajú hru podľa textu, obecenstvo si sadne. Čo zahrajú, to sa im stane. | Každý deň odohrá jednu hru. | Herec, ktorého niekto udrie uprostred hry. |
| Butler | Vynáša peniaze z cudzej firmy, ktorú mu určíš. Po štvrtej návšteve firma skrachuje. | Každý deň obslúži jednu cudziu firmu. | Porážka v boji. |
| Doctor | Roznesie strach z choroby a predáva na ňu liek. | Každý pacient nakazí ďalšieho a všetci platia tebe. | Deň bez lieku. Kto vydrží, zistí, že chorý nebol. |
| Doomsday | Hodiny vystúpia nad strechy, každým dňom rastú a odpočítajú mestu tri dni do konca. Ľudia rozdávajú, spovedajú sa a poslúchajú. | Po konci začne odpočet znova. | Niečo zasadené, kým hodiny bežia. |
| Dare | Vezme ľuďom strach a s ním rozum. Stavia sa na všetko. | Každý večer hrá v kasíne alebo na ulici a výhry sú tvoje. | Tri výhry po sebe v hode jeho mincou. |
| Behemoth | Čierny teriér ohlodáva dom, ktorý ukážeš. Kto ho udrie, má pred sebou na minútu obra. | Každý deň ohlodá jeden dom. | Jedlo. Nakŕmený zaspí. |
| Ripper | Prvé lusknutie vyberie obeť a začne lov. Druhé ho ukončí, nech je kdekoľvek. Milosť ho odvolá. | Každý deň jedna obeť. | Lampáš v ruke. Svetlo ho spomalí. |

## Lusknutie (kláves C)
Predmet v ruke má prednosť, potom amok, na ktorého sa díva. Klik = jeho moc hneď, podržanie = to, čo by robil celý deň, zakrádanie = milosť. Ripper: prvé lusknutie začne lov, druhé ho ukončí.

## Predpoklady (môj návrh)
- Skutočného hráča svet amoka po 20 minútach vypľuje, nech Argos robí čokoľvek. Ľudia mesta tam ostávajú.
- Do Devourera sa dá vojsť v zakrádaní; inak by sa k pierku nikto nedostal.
- Človek v bruchu je po siedmich dňoch mŕtvy; vymazaný Red Moonom zmizne aj zo spomienok, magnát a politik v úrade sa vymazať nedá.
- Peniaze sú vždy prevod z úspor mesta alebo z firmy (`economy/api/CityMoney`), nové nevznikajú.
- Staré svety: sentimonštrá zmiznú a koho držali, je voľný (`Sentis.migrate`).

## Kyselina, Doomsday a Theatre (zakladateľ 26. 12., 21:11)
- **Kyselina** (`reign/Acid`, tekutina `realms_elite:acid`): v bruchu nahradila lávu. Nehorí, leptá živých aj predmety a pomaly rozožiera drevo a bloky, ktoré v nej ležia. Argosovi a Elite neublíži. Staré brucho sa prerobí samo.
- **Doomsday**: na odpočet vystúpi 18 blokov nad mesto a rastie až na pätnásťnásobok; svetlo sa šíri v kruhoch a na konci udrie zvon. Slabina ostáva: niečo zasadené, kým hodiny bežia. Po zastavení klesne a zmenší sa.
- **Theatre**: hra trvá asi pol minúty, má šesť replík a tri konce podľa voľby. Údel odohrá jednu hru denne aj bez publika.
- Predpoklady (môj návrh): farba kyseliny jantárová, veľkosti a dĺžka hry. Test `reign_acid`, `reign_spectacle`, snímky `REVIEW_SCENE=predstavenie`.

## Kód
- Pravidlá `elite/reign/Amoks{Abyss,Mind,Town,Wild}`, spoločný život `Sentis`, jeden druh = jedna trieda `Amok`. Pravdu má `Reign.Servant` (`notes` = ľudia v jeho moci), telo je len podoba.
- Svety `Abyss` a `AbyssGenerator` (dimenzie `realms_elite:moon`, `realms_elite:belly`). Mesiac sa po 192 blokoch opakuje, nad ním visí odraz mesta.
- Telá `AmokEntity` cez GeckoLib, sochy a väzni `Echo`, veci `Prop`, portrét `PortraitItem`. Modely a pohyby `tools/art/elite/amoky/models.mjs`, výroba `python3 tools/art/elite/amoky.py`.
- Búranie vždy cez `Ruins.smash`.
- Testy `reign_amoks`, `reign_holder`, `reign_moon`, `reign_abyss`, `reign_money`; snímky `REVIEW_SCENE=amoky`, `svety`, videá `amoky_pohyb`, `amoky_moc`.
- Nový herný test potrebuje aj `test_instance/<meno>.json`; stráži to `GameTestFilesTest` (tri testy 2. časti bez neho nikdy nebežali).
