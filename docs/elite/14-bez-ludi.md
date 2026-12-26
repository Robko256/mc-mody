# Argos bez ľudí: tvory, klávesy a zánik (26. 12.)

## Dohodnuté (zakladateľ, 26. 12., 22:16 a 22:20)
- Kĺzanie, premena a štít sú schválené.
- Každá moc, amok aj akuma musí fungovať na obyčajné tvory v prázdnom svete, bez Civilization a bez ľudí, „len tak for fun“.
- Red Moon bez čakania, luská sa, ako chce, aj na tvory; dá sa doň vojsť. Rušenie má vlastný kláves.
- Hra má stále ukazovať, čo klávesy práve robia.
- Obete zanikajú morfingom, nie časticami. Všeobecne animácie namiesto častíc.
- Pokoj a strach v meste (E5) bol nezrozumiteľný; na tróne má byť Argos väčší (E8); tvár nad mestom (E22) nefungovala.
- Neskôr: zvláštny útok vejára, odveta štítu, rýchlosť a super skok na spustenie.

## Ako to je v kóde
- `reign/Beasts`: čo pravidlo robí s mysľou človeka, má tvor ako náladu (zúrivosť, strach, oddanosť, nehybnosť, pokoj). Nálady sa neukladajú. `Sentis.use` ju použije vždy, keď pravidlo druhu nenašlo človeka; nový druh bez vlastného účinku na tvora patrí do `Beasts.use` alebo `Beasts.area`.
- Zadržaný tvor (mesiac, brucho, portrét) je celý v `Reign.Note.beast`; v cudzom svete stojí len jeho podoba. Bossovia sa nezadržiavajú, len zrania.
- Zánik: `Beasts.vanish` pošle obraz, `client/Morphs.vanish` telo zakryje kožou a rozloží. Nikdy nerob zánik obláčikom.
- `Mights.plan` rozhoduje o lusknutí a z toho istého rozhodnutia sa píše nápis na obrazovke (`PlumeNetwork.Hints`). Nové správanie lusknutia patrí tam, inak by nápis klamal.
- Klávesy: C lusknutie, Z zánik (so zakrádaním vojsť dnu), Alt + 1 až 8 moci (podržať = hlbšia podoba), R a koleso ostávajú. Všetko sa dá prekliknúť v nastaveniach.
- Krátke obrazy namiesto prachu: `Arcana.burst`, `ring`, `line` s farbou → `client/Sparks`.
- Do tela tvora sa vchádza cez Possession: Argos sa ním stane a tvor sa vráti, keď podobu zloží (`Flock.worn`).
- Okno Svet má prvé miesto „Okolo teba“: pokoj a strach do 48 blokov, hneď a zadarmo.
- Trón: `AstralService.enthrone`, o 70 % väčší, kým sedí.

## Pripomienky z hrania (zakladateľ 27. 12., 0:24)
- **Bez lúčov**: Red Moon berie, vymazáva aj vracia len hmotou morfingu, a tá je červená (`Morphs.red`). Výjavy s lúčom sú zmazané, aj z Theatre; nevracaj ich.
- **Vypustenie**: lusknutie v zakrádaní najprv pustí všetkých, koho mesiac alebo Devourer drží (`Mights.holding`), až ďalšie amoka odvolá. Tvory sa z hmoty zložia späť (`PlumeNetwork.RETURN`, `Morphs.back`). Počet je v nápise na obrazovke.
- **Behemoth**: podržané lusknutie z neho spraví obra, druhé ho upokojí; úder platí ďalej. Rast amokov je plynulý (`AmokEntity.grown`).
- **Telo pre morfing** majú len bytosti, ktoré prejdú `Morphs.fleshy`; mora, motýľ a drak nie, inak hra spadne.
- Snímky `REVIEW_SCENE=mesiac`, `mory`.

## Predpoklady (môj výklad)
- Z obyčajného tvora vznikne náhodný akuma, ktorého Argos ešte nemá; zviera s vlastným druhom (líška, vlk, kôň…) má svojho.
- Zánik človeka jedným klávesom ide len s Red Moonom, hráča nezruší nikdy.
- Tvár na oblohe čaká už len 10 sekúnd.

## Testy
`reign_wild`, `reign_wild_akumas`, `reign_wild_mights` (svet bez jediného človeka), snímky `REVIEW_SCENE=argos_volne`.

## Boj a pohyb (zakladateľ 26. 12., 22:16)

Zadanie: „Vejár by mohol tiež útočiť nejako špeciálne“, „rýchlosť a super jump, ktoré by sa spúšťali“, „štít nejaké spätné útoky, lebo keď mám veľa nepriateľov, nestihnem ujsť“. Pravidlá drží `reign/Prowess`, klávesy `client/Wings` a `client/PlumeClient`. Čísla sú návrh.

| Čo | Ako | Účinok |
| --- | --- | --- |
| Perá z vejára | ľavý klik s otvoreným vejárom | pred neho vyletí rozvinutý chvost z jedenástich pier, 16 blokov, rana 10, odhodenie, prestávka 1,5 s |
| Odveta štítu | zakrádanie s otvoreným vejárom; sama po piatich ranách, pri troch nepriateľoch v okolí už po dvoch | zadržané rany × 1,5 (8 až 40) každému nepriateľovi do 10 blokov a odhodenie na všetky strany; vejár sa na 2 s zavrie |
| Super skok | zakrádanie + skok na zemi, s klávesom dopredu aj ďaleko | druhý skok vo vzduchu roztvorí plášť; pád nebolí |
| Rýchlosť | kláves vľavo od jednotky (dá sa zmeniť) | 2,5-násobná chôdza a vyšší krok, kým ju nevypne alebo sa nepremení späť |

Odveta sa netýka dobytka, ľudí okolo ani jeho služobníkov, len príšer, hráčov a toho, kto po ňom ide. GameTest `reign_prowess`, videá `REVIEW_SCENE=argos_boj`.
