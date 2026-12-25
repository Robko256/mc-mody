# 52 Kontrola budov podnikov

Zadanie zakladateľa (25. 12. 2026): skontrolovať budovy bánk, poisťovní, investičných spoločností a burzy.

## Čo kontrola našla a čo je opravené
| Nález | Kde | Oprava | Už postavené budovy |
|---|---|---|---|
| Vnútorný dverný rám mal otvor pol bloku, hráč neprešiel do kancelárií | všetky budovy s vnútornými rámami | `VenueBlock` (zárubňa 1,6 px) | platí |
| Výťah v rohu s obkladom hráča neodviezol | investicna5 | `LiftBlock` (voľný stred stačí, hráč sa posunie do stredu) | platí |
| Vchod bez dverí | banka5, investicna2 | medené dvere a bočné sklá | len nové |
| Galéria a poschodia bez cesty hore | investicna2 | dva výťahy | len nové |
| Trám alebo nábytok v otvore schodiska | banka1, investicna1, investicna5, investicna6, burza1 | odstránené | len nové |
| Luster visel vo vzduchu | banka4 | reťaz po strop | len nové |
| Tmavé kúty | investicna3 | svetlá | len nové |
| Obrazy vo vzduchu bez steny za sebou | investicna1, investicna3, investicna8, poistovna1, poistovna4 | odstránené | len nové |
| Veľké zamurované povaly | banka2, banka8, poistovna9, poistovna10, investicna5 | rebrík, svetlo, sudy a knihy | len nové |

Opravy plánov robí `tools/art/podniky/opravy.py` (dá sa spustiť opakovane; číslami tvarov nehýbe). Plány negenerovať nanovo.

## Ako sa kontroluje
- `dev/VenueAudit` prejde budovu od vchodu skutočným pohybom hráča (0,6 × 1,8) po schodoch, rebríkoch a výťahoch. Zlyhá pri nedostupnom úradníkovi, uzavretom priestore od 40 miest, visiacom bloku alebo chýbajúcich dverách. Beží ako GameTest `venue_audit`.
- `REVIEW_SCENE=prehliadka tools/review/capture.sh economy sk_sk` odfotí každé poschodie (asi 5 minút). `REVIEW_CHECK_ONLY=1` len kontrola bez snímok, `REVIEW_VENUES=banka1,burza1` len vybrané budovy. Správa je v `economy/run-review/prehliadka.txt`.

## Vedome ponechané
Malé dekoratívne vežičky a kúty pod 40 miest ostávajú bez prístupu.
