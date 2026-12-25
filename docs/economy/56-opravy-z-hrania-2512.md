# 56 – Opravy z hrania zakladateľa (25. 12. večer)

## Dohodnuté (zadanie zakladateľa)
- Vchod Centrálnej banky má **posuvné dvere v troch dieloch** namiesto drevených.
- Ľudia v osade sa majú dať do reči, tvory z našich modov majú po zásahu sčervenieť, plagát má byť vidno na tabuli, stavby majú mať aj iné než finančné podniky, rada „Dobehni súpera“ nebola zrozumiteľná.

## Hotové
- **Posuvné dvere** (`content/SlidingDoorBlock`, `SlidingDoorEntity`, `client/SlidingDoorRenderer`, modely `tools/art/posuvne.py`): tri krídla, krajné sa zasunú do steny na svoju stranu, stredné po zadnej koľajnici za pravé. Otvoria sa samy pred hráčom, obyvateľom a návštevníkom, zvieratám a príšerám nie. Sú 3 × 3 (`sliding_door`) a 3 × 2 (`sliding_door_low`), obe sa dajú vyrobiť. V zatvorenej budove podniku pustia len svojich, ostatní kliknú a zadajú PIN (`VenueAccess.opensFor`). Centrálna banka sa v starom svete prestavia sama.
- **Rozhovor**: klik na obyvateľa osady otvorí kartu človeka, nie knihu osady. Človek pozdraví podľa vzťahu a hovorí ďalej, koľkokrát hráč chce (nálada, povaha, práca, bežné reči). Dôvera rastie len prvým rozhovorom dňa. Práca a bývanie sú na karte pod tlačidlom (`PersonMenu.addBook`).
- **Plagát predajne** visí na tabuli, na ktorej ho hráč kúpil: papier s menom firmy a jej tovarom (`Shop.posterAt`, `PowerService.shopPosters`). Plagát kúpený v staršej verzii sa zavesí po kliknutí na tabuľu.
- **Budovy pre všetky podniky**: 21 stavieb v štýle Hlavné mesto (`tools/art/podniky/remesla.py`), každý typ firmy má aspoň jednu. Predajňa má pult, ktorý hneď patrí firme. Vzhľad majú jeden, voľba „mestský vzhľad“ ostáva finančným domom. Pekáreň a kancelársky dom majú rebrík na povalu, sklad má posuvnú aj zadnú bránu.
- **Rada**: hovorí, čo zlepšiť, koľko má konkurencia a koľko hráč, a čím to dosiahne.
- **Zásah**: motýle, mory a ľudia kultu po zásahu sčervenejú ako ostatné tvory.

## Návrh (môj predpoklad)
- Ceny nových budov 4 000 až 20 000 €, lacnejšie než finančné domy.
- Tie isté budovy stoja aj v osade; vlastný vzhľad pre každý typ podniku je možný ďalší krok.
