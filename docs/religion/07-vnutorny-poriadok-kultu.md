# Kult ako protiklad cirkvi: vnútorný poriadok kultu zakladateľa (29. 12. 2026)

Platí len pre kult zakladateľa (`God.FOUNDER`), ostatné kulty majú poriadok z `05-kult-v-hre.md`. Pravidlá `core/Inner`, svet `world/InnerService`, krypta `world/CryptLife`, okno `client/CultScreen` (stránky Kukly a Obrad).

## Dohodnuté (zakladateľ 29. 12.)
- Cirkev je početnejšia, kult silnejší vplyvom. My lámeme myseľ, oni liečia.
- Kto umrie, ide do **kukly**; z kukiel sa rodia noví symbionti.
- **Pápež a arcikardinál** nie sú symbionti: stvoril ich zakladateľ so Supreme, existujú od začiatku a lojálni sú len jemu.
- **Kardinálov svätí zakladateľ**, vojde do nich symbiont, nikdy nezradia. Počet je obmedzený, musí existovať možnosť zmeny.
- **Biskupa menuje zakladateľ**, ostatných si dopĺňa kult sám. Konkláve nie je, len vysviacky.
- **Zradca** je mučený a zomrie.
- Kult a zakuklení idú ruka v ruke, neprekrývajú sa: školy, úrady, opozícia a obchod patria zakukleným.

## Návrh (čísla a podrobnosti, Claude)
- **Kukly:** najviac štyri, od 2. úrovne. Vlastný mŕtvy ide do kukly vždy, cudzí len keď je krypta bez kukly a nechodil na omšu. Vyvoleného možno zakukliť zaživa. Po 7 nociach je zrelá: kardinál, oheň (rodina sa pripúta ku kultu, vplyv +5 %), alebo symbiont pre zakuklených.
- **Kardináli:** dvaja od 4. úrovne, štyria na 5.; každý drží inú moc. Nový symbiont zrastá 3 dni, skúsený hneď. Výmena: „Vziať symbionta späť“, telo zomrie, symbiont sa vráti do kukly.
  - Veritelia: dary a zbierka +50 %. Rozdúchavači: silnejšia nálada, príkazy na vplyvných trvajú polovicu. Mlčiaci: cirkev lieči 7 nocí namiesto 3, bez daru +14 dní. Našepkávači: týždenne tajomstvo, EliNews dvojnásobne.
- **Päť stupňov:** Rana, Prijatie, Tajomstvo, Odlúčenie, Nové meno; o jeden za týždeň, strop podľa hodnosti. Váha kultu = súčet stupňov, váha cirkvi z jej duchovných a veriacich.
- **Boj o človeka:** silnejšia cirkev každý týždeň začne liečiť jedného (najplytšieho) človeka, slabšia každý druhý. Nočný obrad ho vráti. Silnejší kult týždenne zlomí vieru jedného veriaceho.
- **Zrada:** vyliečený, ktorý pozná Tajomstvo, zradí. Visí tri noci v ráme pred oltárom, každú noc vysloví jedno meno do archívu a tretiu zomrie (a ide do kukly). Exorcista ho zachráni, ak kult od týždňa pred zradou nemal obrad. Zakladateľ ho môže pustiť.
- **Nálada mesta:** nočný obrad raz za 7 dní dá mestu strach, hnev, závisť alebo spokojnosť; veriaci cirkvi cítia polovicu.
- **Proroctvo:** od 3. úrovne raz za 14 dní: smrť, hanba cirkvi, veriaci cirkvi príde k nám. Splnené do 7 dní prehĺbi všetkých a pridá 10 % vplyvu, nesplnené uberie.

## Pre ostatné mody
- `EliteApi.hatch(server)` vyberie zrelú kuklu a vráti `EliteApi.Symbiont(id, meno, koľko ľudí prežil)`; nový symbiont zakuklených vzniká len takto.
- Starý svet: pri prvom dni sa doplní arcikardinál, doterajší arcikardinál je kardinál, stupne sa dopočítajú podľa hodnosti.

## Modely
Kukla `geckolib/.../cult/cocoon{,_open}` je zo schváleného konceptu zakuklených, rám `tools/art/religion/ram.py`, hmota symbionta `sluz` v `tools/art/elite/vyjavy.py` (`Act.SLUZ`), póza `Gesture.BOUND`.

## Overenie
JUnit `InnerTest`, GameTest `cult_inner`, snímky `REVIEW_SCENE=kukly tools/review/capture.sh religion sk_sk`.
Neoverené: dlhé hranie rukou, boj s cirkvou v bežiacom meste, viac hráčov.
