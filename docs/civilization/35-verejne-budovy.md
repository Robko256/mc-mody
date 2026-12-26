# Verejné budovy, kúpele a hry v aréne

Posledná časť konceptu mesta z [33](33-ludia-velkomesta.md) a [34](34-mestske-domy-a-ulice.md). Zakladateľ 26. 12. o 12:36: „môžeš kódovať všetko, čo si urobil“, s využitím knižníc, blokov a jeho starších pripomienok.

## Ako je to v hre
- **Radnica**: štít v mestskej farbe a veža s hodinami, ktoré idú podľa herného času a o šiestej a dvanástej zvonia. Výťah vedie z prízemia až k zvonu, hore je poradná sieň otvorená do krovu, v krídle archív a byt.
- **Pokladnica (banka)**: schody, šesť stĺpov, dva levy, sieň s prepážkou cez celú šírku, za ňou úradníci a trezor za mrežou.
- **Krčma (kaviareň)**: terasa so stolmi a vlajočkami, výčap s kuchyňou, tri hosťovské izby s ôsmimi lôžkami, v podkroví čitáreň.
- **Kúpele** (nový druh, dvaja kúpeľníci): bazén pod medenou kupolou s levou fontánou, prezliekareň a odpočiváreň. Pec minie denne 8 dielov dreva a jeden na každých štyroch ľudí. Kúpeľník obslúži 60 ľudí: spokojnosť +5, zdravie +10, choroba o 30 % zriedkavejšia. Večer sa v bazéne ľudia kúpu, hráčovi teplá voda hojí rany. Bez dreva je voda studená a budova hlási poruchu.
- **Aréna** (nový druh, štyria gladiátori): stupňovité hľadisko okolo piesku, pod ním chodba so zázemím. **Hry sú každý siedmy deň večer**, treba aspoň dvoch gladiátorov, jeden zabaví 40 ľudí. Diváci si kúpia lístok (dvadsatina dennej mzdy, deti polovica, príjem osady), sadnú si do hľadiska a tri dni majú spokojnosť +6. Gladiátori bojujú vo dvojiciach, nikto sa nezraní. Deň hier hovorí stránka budovy aj správa pre obyvateľov.
- Budovy majú vlastné farby pre každé zo šiestich zameraní. Hlavné mesto si necháva svoje, pribudli mu len kúpele a aréna. Tehla na verejných budovách nie je (staršia pripomienka zakladateľa), sú z mramoru a omietky.
- **Deväť nových kusov** `town_*`: hodiny na štít a na vežu, oblúk arkády, hladký stĺp, lev, socha, levia fontána, kúpeľná pec, gong a bronzové dvere.
- Staré radnice, pokladnice a krčmy v uložených svetoch stoja ďalej (`stavby/stare.txt`).

## Predpoklady (nerozhodnuté)
- Názvy Pokladnica a Krčma ostali, zmenil sa vzhľad. Čísla vyššie (sedem dní, tri dni, spokojnosť, drevo, lístok) určil Claude.
- Ostatné budovy (tržnica, kostol, škola, dielne…) sú v [37](37-ostatne-budovy.md).

## Nástroje
`tools/art/civ/bloky_mesto.py` (bloky) → `verejne.py [druh]` (plány aj so zariadením; `zariadenie.py` ich zámerne preskočí) → `katalog.py` po snímkach `REVIEW_SCENE=verejne`. Jedno zameranie s interiérmi: `verejne_trade`, námestie, hry a kúpanie s ľuďmi: `hry`. Kód: `world/LeisureService`, testy `civ_leisure_baths`, `civ_leisure_games`.

## Opravené popri tom
- Kvety z plánu na kameni či piesku hneď vypadli a stavba sa nikdy nedokončila. Staviteľ teraz pod nimi vymení zem (`BuildService`).
