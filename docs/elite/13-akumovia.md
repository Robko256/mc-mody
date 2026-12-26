# Elite 13 – Akumovia Argosa (4. časť prerábky, 26. 12. 2026)

Dvadsaťosem akumov nahradilo starých dvanásť agentov (`07-autorita-a-esencia.md`, časť o agentoch už neplatí). Všetkých schválil zakladateľ 26. 12.; čísla sú návrh.

## Dohodnuté
- Akumovať sa dá ktokoľvek. Druh vyberá Argos v okne, kde vidí obrázok, krivdu, moc aj slabinu; navrchu sú tí, ktorí sa k človeku hodia.
- Naraz žijú najviac **traja**. Ultrakuma dá mocnejšiu podobu.
- Človek má mužskú a ženskú podobu (Blackout je len silueta). Akuma ide najprv po tom, kto hostiteľovi ublížil, potom po meste.
- Každého porazí **jeho vlastná medicína**. Každý vie útočiť aj na obyčajných ľudí.
- Pred premenou je **Intrusion**: každý druh má vlastný svet a tri vety.
- Nočný páv je zároveň Argosov kôň: klik nasadne, klik v zakrádaní otvorí okno.
- Premena ide vždy cez `reign/client/Morphs` (fialová hmota z môr).

| Akuma | Krivda | Čo robí | Údel (každý deň) | Medicína |
|---|---|---|---|---|
| Monte Cristo | Koho zradil priateľ. | Uhádne, kam nepriateľ stúpi, a zavrie tam klietku. Ľudí berie z ulíc a stavia ako figúrky na svoju šachovnicu. | Každý deň vezme mestu dve figúrky. | Nalákať ho do jeho vlastnej klietky. |
| Strings | Koho vodili klamstvami. | Kto pri ňom zaklame alebo sa vyhovorí, visí na nitkách. Ľudí si vyberá podľa toho, kto je najmenej čestný. | Každý deň zavesí dvoch klamárov. | Spýtať sa ho, kto tu klame. |
| Frostbite | Komu zlomili srdce. | Zmrazí nepriateľa na mieste. Mestu zamrznú city: nikto nie je smutný a nikto nikoho nemá rád. | Každý deň zmrazí city polovici mesta. | Odraziť mráz štítom. |
| Gorgon | Na koho ukázali krivo. | Kto sa jej pozrie do očí, skamenie. Plazí sa ulicami a z ľudí robí sochy. | Každý deň skamenejú traja ľudia. | Držať v ruke sklenenú tabuľu, keď sa díva. |
| Stitched | Koho odmietli. | Zoberie nepriateľovi účinky a silu a prišije si ich. Rastie, naraz udrží dve cudzie sily. | Každý deň zoberie trom ľuďom to, na čo boli hrdí. | Nechať si vziať silu, keď máš na sebe účinok slabosti. |
| Hyde | Kto roky dusil hnev. | Pokojná podoba prosí o pomoc a rany ju liečia. Beštia udiera do zeme a mesto sa jej bojí. | Každý deň vystraší ôsmich ľudí. | Trikrát uhnúť úderu beštie, aby trafila seba. |
| Verbatim | Komu nesplnili sľub. | Čo pri ňom hráč povie, stane sa doslova: zmizni, horí, zmrzni, nehýb sa. Dobrá veta aj pomôže. | Každý deň vezme dvoch za slovo. | Spýtať sa ho: kto ťa zastaví? |
| Undertow | Kto stratil blízkeho. | Okolo neho je dno mora. Nepriateľ nemá dych, dýcha len pri lampách, a kotva ho drží na mieste. | Každý deň stiahne na dno dvoch ľudí. | Omotať ho železnou reťazou. |
| Plus One | Koho si nikto nevšimol. | V každej skupine je o jedného viac. Kým hrdinovia bojujú spolu, nezrania ho. Na človeka jeho priatelia zabudnú. | Každý deň pripraví troch ľudí o miesto pri stole. | Zostať s ním sám a zasiahnuť ho štyrikrát. |
| Freefall | Koho zhodili z miesta. | Otočí smer pádu. Nepriateľ letí hore a potom spadne, ľudia ostanú visieť vo vzduchu. | Každý deň pustí k oblohe dvoch ľudí. | Udrieť ho zhora. |
| Sisyphus | Čia práca vyšla nazmar. | Nič sa pri ňom nedokončí: postavený blok spadne, súper sa vráti o osem sekúnd a porazený začne odznova. | Každý deň vyjde práca nazmar desiatim ľuďom. | Zbiť ho takmer dohola a šesť sekúnd ho nechať tak. |
| Governess | Komu sa vysmiali. | Dá nepriateľovi príklad. Kto do dvadsiatich sekúnd neodpovie správne, je na pol minúty malý ako dieťa. | Každý deň uverí tvojej vete dvanásť ľudí. | Odpovedať správne a hneď sa opýtať jej. |
| Bride | Kto ostal stáť pred oltárom. | Priviaže nepriateľa k tomu, kto je najbližšie, ďaleko od seba nezájdu. Ľudí v meste zosobáši podľa seba. | Každý deň spojí tri dvojice. | Vrátiť jej prsteň: podať zlato. |
| Martyr | Koho potrestali neprávom. | Každý úder ho zväčší a bolí aj toho, kto udrel. Nepriateľa pripúta na pranier. | Každý deň sa desať ľudí odvráti od vládcu k tebe. | Desať sekúnd ho neudrieť a potom z neho holou rukou strhnúť rozsudok. |
| Majority | Koho hlas sa nerátal. | Nepriateľ do rána onemie, nenapíše ani slovo. Človek sa pridá k väčšine, teda k tebe. | Každý deň získa desať ľudí a presadí jeden tvoj zákon. | Podať jej papier: jej zahodený hlas. |
| Overtime | Koho zodrali. | Dotyk pridá nepriateľovi roky: spomalí a zoslabne. Cudzej firme zostarnú stroje a peniaze idú tebe. | Každý deň zostarne jedna konkurenčná firma v tvoj prospech. | Podať mu hodiny. |
| Rematch | Kto prehral podvodom. | Po každom zásahu vráti nepriateľa o päť sekúnd. Porazený vstane a súboj sa opakuje. | Každý deň si šesť ľudí spomenie na staré účty. | Poraziť ho trikrát v súboji jeden na jedného. |
| Forecast | Komu sa vysmiali, keď varoval. | Privolá búrku a blesk na označené miesto. Čím horšie je na tom nepriateľ, tým silnejší blesk. | Každý deň nastaví počasie podľa toho, ako sa mesto bojí. | Nalákať ho na miesto, ktoré si sám označil. |
| Postscript | Čie slová nikto nečítal. | Nepriateľ dostane list, kým ho nedočíta, nehne sa. Ľuďom doručí, čo si mysleli a nikdy neposlali, a prečíta to aj tebe. | Každý deň doručí tri zamlčané listy. | Doručiť knihu alebo list jemu. |
| Blackout | Koho prácu nikto nevidel. | Zhasne svetlá v okolí a nepriateľ nevidí. V tme sa mu objaví za chrbtom. Na človeka v tme mesto zabudne. | Každý deň zabudne mesto na troch ľudí. | Prísť k nemu s lampášom v ruke. |
| Blueprint | Komu ukradli zásluhu. | Vygumuje nepriateľovi zem pod nohami. Domy prekreslí na modrý výkres. Všetko sa vráti. | Každý deň prekreslí kus mesta. | Podať mu mapu mesta. |
| Elder | Z dedinčana. | Zazvoní a dedina ide na nepriateľa. Ľudia sú ti oddaní a platia ti desiatky. | Každý deň ti vyberie desiatok. | Zložiť mu zvon zozadu holou rukou. |
| Bastion | Z železného golema. | Vytiahne zo zeme kruh hradieb na tri minúty. Tvoj dom ochráni, cudzie mesto zavrie, kým nezaplatí. | Každý deň vyberie od mesta mýto. | Vziať mu kvet z hrude spredu holou rukou. |
| Cerberus | Z vlka alebo psa. | Nájde kohokoľvek a skočí naňho z diaľky. Ty vidíš, kde cieľ je. Doma stráži a hlási cudzincov. | Každý deň drží okolie v strachu. | Dať mu kosť a potom mu holou rukou zložiť obojok. |
| Insomnia | Z phantoma. | Vezme mestu spánok a na nepriateľov pošle phantomov. Za každú noc je ich viac, unavení ľudia ťažšie odmietajú. | Každú noc nespí celé mesto. | Zostreliť lampáš z jeho chvosta. |
| Echo | Z papagája. | Počuje všetko, čo pri ňom kto povie, a zopakuje ti to. O nepriateľovi povie, kde je a čo drží. | Každý deň ti prezradí jedno tajomstvo. | Nalákať ho na zrnká. |
| Heist | Z líšky. | Prinesie ti najcennejšiu vec z cudzieho batoha alebo truhlice, na ktorú ukážeš. Do trezoru nevlezie. | Každý deň vyberie peňaženky piatim ľuďom. | Vymeniť jej kľúče za sladké bobule. |
| Nočný páv | Z koňa. | Tvoj páv na jazdu: klikni a letíš. Roztvorený chvost zastaví každého, kto ho uvidí. | Čaká na teba. | Dať mu zlatú mrkvu, keď na ňom nikto nesedí. |

## V kóde
Druh a čísla `core/Akuma`, pravidlá `reign/Akumas*`, svety Intrusion `astral/Stages`, ponuka `astral/Meeting`, okno `reign/client/ReignScreen`. Každá moc a slabina má GameTest (`reign_akumas`, `reign_medicine`). Modely a textúry `tools/art/elite/akumy.py`, obrázky do okna `tools/art/elite/akumy_ikony.py`. Snímky `REVIEW_SCENE=akumovia`, `akumovia_ikony`, `akumovia_svety`, videá `akumovia_pohyb`, `akumovia_moc`.
