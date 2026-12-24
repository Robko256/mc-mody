# 27 Osada, mesto Economy a štát ako jedno miesto (24. 12. 2026)

Podklad: body 1 a 2 z `docs/dev/kontrola-civ-gov.md` (mesto Economy nie je osada hráča, prepojenie osady a štátu je tenké) a nález z hrania, že nový hráč nemá 1 000 € na štát.

## Dohodnuté (zakladateľ)
- Q5-A z `13-koncept-celeho-modu.md`: abstraktné mesto Economy sa stane hráčovou osadou; kým má málo ľudí, zvyšok dopytu tvorí „okolie“. Zakladateľ to 23. 12. odsúhlasil.

## Ako som to vyložil (Claude, zakladateľ nepotvrdil)
- **Mesto nesie meno osady.** Najstaršia osada sveta je sídlo mesta. Prehľad „Ekonomika mesta“ píše „<meno osady> a okolie · N ľudí v osade“. Domácnosti, firmy a banky Economy ostávajú ako okolie a počítajú sa ďalej rovnako. Háčik `sk.realms.economy.api.CityApi`.
- Ekonomiku mesta som nenahradil ľuďmi osady. Osada má dnes desiatky ľudí, mesto 200 domácností; nahradenie by rozbilo trh, banky aj burzu. Osada s mestom už obchoduje za jeho ceny (C6) a jej ľudia sa rátajú do štátu (C9).

## Osada a štát
- **Štát platí osade.** Z každej položky rozpočtu (dávky, služby, stavby, poriadok) ide sídlam na území štátu diel podľa počtu ľudí: ľudia osád / (ľudia osád + ľudia mesta). Peniaze prídu do pokladnice osady, v jej rozpočte je to riadok „Peniaze od štátu“ (`Budget.Flow.STATE`). Pomoc firmám ostáva len mestu. Štát bez mesta Economy (druhý a ďalší) míňa celý rozpočet na svoje osady; predtým nemíňal nič.
- **Služby štátu zlepšujú náladu** ľudí v osade o 0 až 8 bodov podľa toho, koľko štát naozaj míňa (`GovernanceApi.care`); vysoká daň ju kazí ako doteraz.
- **Vklad pri založení štátu** (1 000 €) zaplatí pokladnica hráčovej osady, keď ho hráč nemá na účte. Okno založenia to napíše, kapitola Štát v sprievodcovi sa odomkne aj s peniazmi v pokladnici osady.
- Daň zo miezd osady, obyvatelia a nálada pre štát ostávajú z C9.

## Zariadenie stavieb osady
- V hotovej stavbe vlastník prázdnou rukou klikne na **truhlicu alebo sud** a otvorí sa sklad osady (v krčme výčap); **knižnica, pult na čítanie a mapový stôl** otvoria knihu sídla. V podrepe a v rozostavanej stavbe ostáva blok obyčajným blokom. Schody ako stoličky sú z docs/economy/47. `world/Furnishings`, tip „Zariadenie stavieb“ v sprievodcovi.
- Predpoklad (Claude): cudzí hráč zariadenie neotvorí, truhlica mu ostáva truhlicou.

## Drobnosti z hrania
- Pozemok Centrálnej banky pri odmietnutom bloku napíše prečo (`realms_economy.cb.plot`); predtým blok mlčky zmizol (štátny stôl, radnica).
- Štítok vpravo hore pri zakladaní štátu píše „Osada“, keď vklad platí pokladnica osady.

## Technika
`Fiscal.Env.towns`, `Fiscal.Town`, `Fiscal.GRANTS` (čo štát poslal od posledného opýtania, neukladá sa), `GovernanceApi.setTownSource/takeGrant/setPurse/care`, `CivilizationApi.setGrants`, `compat/GovernanceLink`.

## Overené
- GameTesty: `StateLinkTest` (štát vidí pokladnicu osady, diel rozpočtu príde a kniha sedí, rozpočet osady ho zapíše), `gov_found_money` (vklad z pokladnice osady).
- Hranie skriptom `REVIEW_SCENE=hranie` (týždeň): štát založený z pokladnice osady.

## Nerobené
- Štrajk a nepokoje štátu nezastavia dielne osady, odvody neberú obyvateľov, zákony radnice a štátu sú stále dva systémy, rody a rodiny sa nepoznajú.
- Mesto Economy patrí stále len najstaršiemu štátu.
