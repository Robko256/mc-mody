# Podsvetie P3: látky, návyk, gangy a zákon

Vetva `claude/project-thread-xzdv5o`, 24. 12. 2026. Základ: schválený koncept [14](14-podsvetie.md) (§4a, §7, §7a, §8, §8a, §11) a pokyn zakladateľa dorobiť rozrobené mody. Čísla a podrobnosti nižšie zvolil Claude (predpoklady).

## Ako to funguje
- **Tri vymyslené látky:** hmlovka, iskrík, čierny med. Bez skutočných názvov, zloženia a postupov; výroba je herná mechanika s ukazovateľmi, nie návod.
- **Bylinkáreň** (149. plán, jedna na osadu, rovnaká pre všetky zamerania) žije aj poctivo z predaja byliniek. V pivnici za falošnou stenou je dielňa a skrytá záhrada. Krytie v % určuje, koľko práce ide na bylinky a koľko do dielne.
- **Várka** má štyri kroky. Hmlovka stráži vlhkosť, iskrík teplotu, čierny med dym pri úľoch. Zlé nastavenie várku zničí a môže zraniť človeka, bloky nikdy. Kvalita podľa zručnosti a nastavenia (hrubý, čistý, majstrovský), riedenie pridá kusy a uberie z mena pečate. Úrovne 1 až 3 za prax a zápisky majstra.
- **Predaj:** štyri štvrte, v každej najviac 3 priekupníci, vplyv v % delený s Tichou Magdou, Kolárovcami a Havranom. Havran kupuje vo veľkom za 55 %, palác predáva o 20 % drahšie.
- **Peniaze:** pri zákaze ide tržba na skutočný účet „čierna kasa“ v knihe Economy. Pranie cez bylinkáreň do 100 % jej tržby je čisté, viac nechá stopu. K tomu výpalné, vozy mimo cla a strážnik na výplate.
- **Návyk** má každý dospelý, kto užíva, aj hráč. Od 30 % je vidno, od 60 % hrozí strata práce, od 85 % krádeže jedla a po 12 dňoch smrť, ak je v svete zapnutá. Dieťa ho nemá nikdy.
- **Odvykačka** na ošetrovni trvá presne 3 herné dni a vždy vylieči. Hráč si pýta odvar tri dni po sebe, užitie liečbu preruší. Radnica určí, od akého návyku sa ľudia posielajú sami.
- **Razia:** pri zákaze a vysokej pozornosti stráž zabúcha a hráč má minútu: schovať, spáliť dôkazy, podplatiť, otvoriť. Berie len záznam skrýše, várku a pokutu, nikdy truhlice, stavby ani inventár. Bez hráča nablízku rozhodne dom sám.
- **Vojna gangov** vznikne, keď hráč súperovi dlho berie zisk. Najviac 7 dní, mŕtvych najviac 1 na 25 obyvateľov (1 až 8), deti nikdy. Dá sa ukončiť zmierom.
- **Dlžníci paláca:** kto pije na dlh, je v zozname. Odpustiť, vymáhať po častiach, ponúknuť prácu v paláci (len dospelým, dá sa vykúpiť).
- **Zákon** v radnici má tri prepínače: nevestinec, alkohol, látky; každý povolený, zdanený 20 % alebo zakázaný. Predvolene sú látky zakázané, ostatné povolené.
- **Nastavenie servera** ako v P2: plné, bez látok, vypnuté.

## Zmeny oproti konceptu
Súperi sú záznamy, nemajú vlastné domy ani postavy. Lôžka odvykačky sú lôžka ošetrovne. Keď surovina v sklade chýba, bylinkár ju nazbiera (pomalšie). V osade s aspoň 20 dospelými sa trocha hmlovky objaví aj bez hráča. Pravidlo „s hráčom nad 85 % návyku neobchodujú“ nie je.

## Technika
`core/Substance`, `Lab`, `Habits`, `Ring`; `world/RingService`, `PlayerHabits`; `net/RingSnapshot`; `client/RingPages`; bloky `LabBlock`, `GrowBlock`, predmet `SubstanceItem`. Aktíva `tools/art/civ/bloky_p3.py`, plán `palac.py` (`herbary`). Snímky: `REVIEW_SCENE=dielna`.

## Overené
JUnit, GameTesty Civilization 136 (10 nových `civ_ring_*`), Economy 62, Governance 83, 16 snímok z hry. Testy pokrývajú várku bez duplikácie, nehodu bez poškodenia blokov, všetky odpovede na raziu, súčet knihy po každom dni, pranie, trojdňovú liečbu aj po uložení, vek, strop vojny, práva cudzieho hráča. Deň 1000 obyvateľov s 5 dielňami a 5 palácmi: 13 ms na serveri v cloude.

## Neoverené
Výkon na MacBooku, viac hráčov naraz, ručné hranie, vyváženie príjmov a návyku.
