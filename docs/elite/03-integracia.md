# Elita hýbe svetom: prepojenie s Economy, Civilization a Governance (25. 12. 2026)

Zadanie zakladateľa 25. 12. 02:28: Elitu zapojiť do Economy, Civilization aj Governance, „my hýbeme svetom“. Výhody vo finančnom sektore má **len zakladateľ**, ostatní členovia nie, nechce konkurenciu. Tým sa mení `02-supreme.md`, časť 7 (tam mali výhodu všetky firmy Elity).

## Dohodnuté
- Výhody banky, poisťovne a investičnej spoločnosti patria len zakladateľovi.
- Elita má vplyv na hospodárstvo, osady aj štáty.
- Religion ostáva koncept; tu je len háčik.

## Economy: výsadné meno (`economy/api/Prestige`)
Economy o Elite nevie. Elite dodá zdroj (`EliteService.prestige`), Economy podľa neho drží dôveru:

| Firma zakladateľa | Čo dostane |
|---|---|
| Banka | Povesť neklesne pod 90 a sama rastie až po 100 (bežné banky po 80). Fámy a zlé správy ju preto nedostanú do paniky. |
| Poisťovňa | Záujem o poistky 150 % bežného. |
| Investičná spoločnosť | Dôvera vo veľké fondy neklesne pod 90 %, jej fondy majú u klientov plné meno hneď, klienti hedge fondu po stratách neutekajú. |
| Ostatné firmy | Úrok z úveru 80 % bežného. Toto má každý, kto v Elite sedí. |

- Peniaze z ničoho nevznikajú. Nedostatok rezerv, zlé úvery a prečerpaný kapitál stoja zakladateľa ako každého; panika z nedostatku rezerv ostáva.
- Výhoda zaniká uvoľnením pozície. Hra nikde nenapíše, že firma patrí Elite.
- Ovládanie sa berie podľa majiteľa firmy v registri (nie podľa väčšiny hlasov na burze).

## Svet: vplyv amokom a akumou (`elite/world/Influence`)
Záložka **Svet** v okne zakladateľa ukáže miesta sveta zo spoločného adresára ľudí (`sk.realms.economy.mind.Folk`): osady (Civilization), štáty (Governance) a mesto (Economy), s priemernou spokojnosťou a strachom ich dospelých.

- **Amok** (ružový motýľ z palice) prinesie miestu **pokoj**: všetkým vnúti spokojnosť 80 % a potlačí strach.
- **Akuma** (fialová mora) prinesie **strach** 80 % a potlačí spokojnosť.
- Drží 7 dní, hmyz sa minie, na jednom mieste drží naraz jeden vplyv.
- Následky počítajú mody, ktorým ľudia patria (`docs/economy/50`): osada má vyššiu alebo nižšiu spokojnosť a výkon, politici hlasujú podľa emócií.
- Zakladateľ vidí do ľudí (`Minds.addSight`): karta človeka mu ukáže všetko.

## Governance: hlasovanie (`GovernanceApi.openMotions/sway`)
Pri štáte záložka Svet ukáže otvorené návrhy s odhadom súhlasu. Akuma návrh **presadí** alebo **zmarí**: každým hlasujúcim pohne o 20 bodov, najviac dvakrát na návrh. Štát nevie, kto to bol; v dôvodoch hlasovania je len „zvláštna nálada v sále“ a klient údaj nedostane. Bez Governance sa nedeje nič (`elite/compat/GovernanceLink`).

## Háčik pre Religion a Magic (`sk.realms.elite.api.EliteApi`)
`seat`, `member`, `holder`, `domain` (stále ID domény, zatiaľ len `authority` zakladateľa), `places` a `sway` ako skutočný zásah člena v odpovedi na prosbu. Cirkev Elity ani prosby tu nie sú.

## Návrh (moje predpoklady, zakladateľ môže zmeniť)
- Lacnejší úver pre bežné firmy ostal všetkým členom; vo financiách nemajú nič.
- Čísla 90, 150 %, 80 %, 7 dní, 80 % a 20 bodov.
- Vplyv je na celé miesto. Ovládanie jedného človeka (okno emócií, ponuka moci, ultrakuma) je ďalšia časť Autority.
- Na mešťanov mesta vplyv zatiaľ nemení ich míňanie (emócie mešťanov ešte nejdú do peňazí).
- Prednosť pri zákazkách z `02-supreme.md` nie je naprogramovaná.

## Neoverené
- Vyváženie: simulácia, či banka zakladateľa nevytlačí všetky ostatné, nebola spravená.
- Hranie rukou, viac hráčov, Mac.

## Testy
JUnit `PrestigeTest` (Economy), `GraftTest.foreignSwayMovesVotes` (Governance), GameTesty `elite_world`, `elite_name`. Snímky `tools/review/capture.sh elite sk_sk` (záložky Svet a Meno).
