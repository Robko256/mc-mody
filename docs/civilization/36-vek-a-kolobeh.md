# Vek ľudí a kolobeh života

Zadanie zakladateľa (26. 12.): „nemôžš dať deda na 27 a potom decko … malo 60 rokov … ten kolobeh treba dodržať … keď skape, tak potom znova sa nejak inak spravia účesy … viac kombinácií“.

## Čo bolo zle
- Ľudia v budovách (`VenueVisitor`) mali telo vylosované z vlastného čísla bytosti, kým okno ukazovalo vek a meno iného záznamu (`Townsfolk`).
- Mešťania nestarli vôbec. Obyvatelia osady starli, ale vzhľad mal len štyri stupne.
- V plnej osade obsadili postele prisťahovalci, deti sa nerodili a osada zostarla naraz.

## Dohodnuté
- Vzhľad vždy zodpovedá skutočnému veku. Ten istý človek postupne starne, zomrie a príde nový, ktorý vyzerá inak.

## Ako to funguje
- **Jedno pravidlo**: `economy/people/Life` (výška, hrbenie, šediny, vrásky, plešina, okuliare, palica). Telo má synchronizovaný vek a podobu, obe z toho istého záznamu ako okno (`Folk.face`). Nový druh človeka musí implementovať `Folk.Source.face`; vek ani podobu nikdy nelosuj z čísla bytosti.
- **Osem období**: batoľa 0, dieťa 5, dospievajúci 12, mladý 18, dospelý 30, zrelý 45, senior 62, starec 76. Každé má vlastné odevy a účesy (`Wardrobe`); odev a účes si človek mení asi raz za desať rokov, tvár, pleť a farba očí mu ostávajú.
- **Mesto**: 48 ľudí žije od narodenia po 66–92 rokov, potom ich miesto zaujme nový človek s iným menom a podobou (`Townsfolk`, `Life.turn`). Úradník za prepážkou začína ako dvadsaťročný a po šesťdesiatke ho vystrieda nový.
- **Osada**: osada nad 12 ľudí s aspoň jedným párom necháva posledné postele deťom (`People.cradles`, asi šestina obyvateľov); prisťahovalci vtedy čakajú a prehľad to napíše (`Migration.Status.KEPT_FOR_CHILDREN`). Šesťdesiat ľudí v 200-ročnej simulácii: stále 2 až 4 deti aj v najhorší deň, v priemere 12 až 13 starých.
- **Nové tvary** (`tools/art/ludia/ludia.py`, jednoduchý štýl podľa [33](33-ludia-velkomesta.md)): 12 odevov, 16 účesov, 3 brady, dve úrovne vrások, viečka a škvrny.

## Predpoklady (Claude, nepotvrdené)
- 1 rok = 2 herné dni, celý život asi 130 až 180 herných dní.
- Magnáti a politici ešte nestarnú; vo svete nemajú telo.

## Overenie
JUnit `LifeTest`, `WardrobeTest`, `PeopleTest.fullTownRenewsItself`; GameTesty `mind_body`, `civ_family_bodies`; snímky `REVIEW_SCENE=vek`.
