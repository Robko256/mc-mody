# Vlastné bloky mesta (sada korun)

Zadanie zakladateľa 29. 12.: mesto prestavať z vlastných blokov, „nie pixely“, krajšie. **Dohodnuté:** len celé bloky s vlastnými textúrami, žiadne prekrývanie. **Čaká na jeho slovo:** prestavba celého Korunova v tomto štýle; zatiaľ existuje len ukážková ulica mimo hry.

- 105 blokov `korun_*`: vápenec, tehla, dlažba, päť omietok, hrazdenie, škridla s hladkým sklonom, okná, výklady, dvere, markízy, okenice, vývesné štíty, erb a vežové hodiny (3 × 3).
- Zdroj všetkého je `tools/art/civ/bloky_korun.py` (textúry, modely, preklady, značky, zoznam `data/realms_civilization/bloky/korun.txt`). Registruje ich spoločná trieda `content/Masonry`; ďalšia sada = ďalší zoznam.
- Sady: `korun_*` ľudské mesto, `oxford_*` a `noc_*` školy a zakuklení. Bridlicu a sivý kameň si mesto berie z `oxford_*`.
- Ukážka: `tools/art/civ/ulica.py <plan.txt>`, fotenie v bežiacom klientovi `tools/review/ziva.sh` (`start`, potom `do "príkazy"`), príkazy sú v `client/review/Live`.
- Domy ulice sú prázdne a nie sú to plány stavieb. Pri prestavbe treba plány s posteľami, pracoviskami a nábytkom, staré do `stavby/stare.txt` a pôdorys v `prve_mesto.py`.
- Známe: opadaná omietka s tehlou pôsobí na čistej stene rušivo, pri prestavbe zjemniť.
