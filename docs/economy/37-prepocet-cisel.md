# 37 – Prepočet čísel Economy (23.12.2026)

Zadanie zakladateľa: výnos akcií a fondov −25 až +40 % za herný rok so skutočnými stratami, pasívne držanie nesmie byť najlepšie, dobre vedená firma zarobí viac, kvalita sa oplatí, žiadne tlačenie peňazí, domácnosti nechudobnejú, všade percentá, hodnoty v configu.

Stav: **Návrh** (hodnoty zvolil Claude, zakladateľ ich nepotvrdil). Vetva `claude/project-thread-hrynar` nad vetvou PR 23.

## Ako sa meralo
`economy/src/test/.../audit/BalanceSimTest.java` (celá Economy bez Minecraftu, herný rok = 364 dní):
- `balance`: 12 seedov × 2 roky; fondy mesta, akcionár, dlžník, podvodník s komplicom, pasívny hráč, pekárne dobrá/slabá s vlastným tovarom aj s tovarom z trhu, cukráreň.
- `longRunWithoutPlayers`: 3 seedy × 4 roky bez hráčov.

## Pred a po (ročný výnos, medián a rozsah)
| Čo | Pred | Po |
|---|---|---|
| Akcia zdravej NPC firmy | +251 % (dividenda sama 289 %) | +3,5 % (−23 až +44), 47 % rokov v strate |
| Akcia firmy v ťažkostiach | – | −11 % (−51 až +31) |
| Dividenda | 289 % | 5,3 % |
| Fond peňažný | −2,5 % | +0,4 % |
| Fond dlhopisový | +7,6 % | +2,1 % |
| Fond zmiešaný | +71 % | +0,7 % (−4 až +3) |
| Fond akciový | −18 % | −8 % (−27 až +11) |
| Fond realitný | −14 % | +10 % (−15 až +21) |
| Akcionár (z vloženého) | +82 až +200 % | +1 % (−12 až +12) |
| Dlžník | −1,7 % | −5 % |
| Podvodník | 0 | 0 |
| Pekáreň dobrá / slabá (zisk z imania 30 000 €) | 415 % / 606 % | 557 % / 477 % |
| Cukráreň dobrá / slabá | – | 515 % / 441 % |
| Domácnosti bez hráčov po 4 rokoch | 290 → 185–222 tis. € | 285 → 455–550 tis. € |
| Banky / mesto / magnáti po 4 rokoch | 250–300 / 137 / 160 tis. € | ~110 / ~25 / 140–175 tis. € |

## Čo sa zmenilo a prečo
1. **Akcie NPC firiem.** Zo zisku firmy idú akcionárom 2 % (`shareholder_bps`), zvyšok sú podiely rodín zakladateľov a ľudí firmy (domácnosti, magnáti). Predtým dostal akcionár celý zisk, preto 250 % ročne. Cena = bežný zisk akcionárov × 16/22/28 rokov (stabilná/rastová/špekulatívna) × forma × ťažkosti × nálada × dlhý trend. Ročné pásmo: cena neklesne pod 75 % maxima a nestúpne nad 140 % minima posledných 52 týždňov (mínus dividendy); neplatí pre firmu v hlbokých ťažkostiach a pri krachu. Denný limit ±10 % ostáva.
2. **Fondy.** Sadzba CB je ročný výnos (`rate_days` 56 → 364), poplatok za správu je za rok, krízový zásah do dlhopisov je menší, akciový a realitný fond rátajú dividendy aj krachy firiem.
3. **Kolobeh.** Mesto týždenne minie štvrtinu prebytku nad 25 000 € na služby domácností; NPC banka vyplatí štvrtinu prebytočného kapitálu vlastníkom. Predtým peniaze končili v bankách a pokladnici a domácnosti chudobneli.
4. **Predajne.** Obsluha majiteľa 40 → 20 a predavača 45 → 25 nákupov denne, zručnosť zvyšuje kapacitu (robotník ×0,92, vyučený ×1,16, majster ×1,4), lepšie suroviny stoja 6/14 % namiesto 12/28 %, kapacita sa ráta v nákupoch (drahý tovar nevysaje mesto), chlieb na trhu 6 → 8 €. Dobrá predajňa teraz zarobí viac než slabá.
5. **Config.** `realms_economy-burza.toml` sekcia `pricing`, `-npc.toml` `shareholder_bps` a sekcia `circulation`, `-commerce.toml` `serve_unit_pct`, `skill_serve_pct`, `materials_*`. Po aktualizácii treba staré súbory `config/realms_economy-*.toml` zmazať.

Nezmenené: úroky úverov, poistné, imania, poplatky registra a licencií, mzdy 80/150/400 €. Simulácia nedala dôvod ich meniť; banka s imaním 500 000 € vychádza na 3–4 herné roky zisku jednej dobrej predajne.

## Čo nesedí alebo sa overiť nedalo
- **Akciový fond je v priemere v strate (−6 %)**, lebo krachuje asi 10 % firmo-rokov, najmä banské firmy (Železné vrchy v 10 z 12 seedov v prvom roku). Je to chyba stavby NPC ekonomiky, nie ocenenia; tri pokusy to zmierniť číslami nepomohli. Treba opraviť banský reťazec.
- **Hráč s predajňou stiahne domácnostiam úspory**, ak zisk len drží (264 → 187 tis. € za rok pri najvýnosnejšej cene). Bez dane alebo povinných výdavkov to číslami vyriešiť nejde.
- Predajňa, ktorá tovar len kupuje na trhu mesta, krachuje (trh ponúka ~32 chlebov denne). Žije len z vlastnej výroby hráča.
- Zisk predajne ~150 000 € ročne z imania 30 000 € je stále vysoký voči investovaniu; je to dôsledok malého mesta a nulových nákladov vlastnej výroby v simulácii.
- „Majstri a všetko naraz“ sa pri chlebe neoplatí (zisk ~0).
- Výnosy fondov mesta vypláca účet burzy (za 2 roky +70 až +90 tis. € pri 1 mil. € hráčov vo fondoch).
- Firmy hráčov na burze sa stále oceňujú 12 týždennými ziskami.
- Neoverené: poistné a škody, banka hráča, investičná spoločnosť hráča (malé príjmy z poplatkov), noviny, PE/hedge/infraštruktúra, magnáti a prevzatia pri nových dividendách, skutočná hra, viac hráčov, Mac.
