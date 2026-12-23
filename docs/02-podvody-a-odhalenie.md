# Podvody a ich odhalenie – spoločný princíp pre všetky mody

Stav k 2026-12-22. Zámer je **dohodnutý so zakladateľom**, pravidlá a tabuľka sú **návrh**. Prvé použitie je v Economy, míľnik 5 ([35](economy/35-faza-2-milnik-5.md)); inak dokument určuje, na čo má byť každý mod pripravený.

## Zámer (zakladateľ)
Mody majú časom uniesť korupciu, podvádzanie a podobné praktiky. Hra ukazuje, že sa to deje a ako to škodí, nie ako návod. Hlavné ponaučenie: ani po dlhom úspechu sa podvod nedá tajiť navždy. Vzniká tým zaujímavé podhubie pre príbehy.

## Pravidlá (návrh)
1. **Každý podvod zanechá stopu.** Peniaze sú v jednej účtovnej knihe, takže nesediaci pohyb v nej ostane. Stopa sa nedá zmazať, len zakryť.
2. **Stopy sa len sčítavajú.** Zakrytie spomalí odhalenie, ale stojí peniaze a samo pridá ďalšiu stopu. Šanca na odhalenie preto časom rastie k istote.
3. **Nikdy nevieš kedy.** Kontrola je náhodná, raz za herný deň v dávke. Hráč nevidí percentá, len náznaky: audítor si pýta papiere, účtovník dá výpoveď.
4. **Čím dlhšie, tým horšie.** Trest a škoda rastú so sumou a časom. Priznanie pred odhalením trest zmierni.
5. **Vidno obete.** Kto prišiel o vklad alebo o prácu, je v správach a v číslach mesta.
6. **Odhaliť môže každý:** audítor, noviny, nespokojný zamestnanec, spolupáchateľ, iný hráč, neskôr súd.
7. **Podvádzajú aj NPC.** Hráč ich môže odhaliť a mať z toho prospech.
8. Hra opisuje podvod v hernej skratke, nie skutočný postup.

## Kde sa to prejaví (návrh)
| Mod | Príklady | Kto odhalí |
|---|---|---|
| Economy | tunelovanie holdingu, skrášlené výkazy, zneužitie informácií na burze, pyramídový fond | audítor, centrálna banka, noviny |
| Civilization | predražená stavba, horší materiál, čierna práca | stavebný dozor, obyvatelia |
| [Governance](governance/01-design.md) (kap. 8) | úplatok, zákazka pre známeho, daňový únik | súd, opozícia, noviny |
| Religion | zneužitie darov | veriaci, rada |
| Maritime | pašovanie, poistený a schválne potopený náklad | prístavná stráž, poisťovňa |
| Magic | falošné artefakty | cech |
| World | falšovaný pôvod tovaru, nájomní lupiči | kupci, stráž |

## Na čo myslieť už teraz
- Každý pohyb peňazí, akcií a majetku má v knihe pôvodcu, príjemcu, dôvod a deň. Záznamy sa nemažú.
- Záznam stopy bude spoločný pre všetky mody (kto, čo, koľko, kedy, kto o tom vie) a číta sa cez spoločné API, aby noviny alebo súd nemuseli poznať vnútro iného modu.
- Prvé použitie: audítor v míľniku 5 Economy (tunelovanie holdingu z míľnika 2).
