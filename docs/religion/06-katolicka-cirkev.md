# Katolícka cirkev v hre (29. 12.)

Zadanie zakladateľa: „katolícku cirkev potrebujeme spraviť, lebo tam musí byť civilization“; grécka viera neskôr s hrdinami. Kult má pocit neprepracovaný.

## Schválené skôr (docs/religion/04)
- Cirkev je o politike a manipulácii; hierarchia farár, biskup, kardinál, pápež; od 5. úrovne ju ovláda kult.

## Ako to funguje
- **Farnosť** je mesto Civilization s kostolom. Farár je obyvateľ, ktorý tam slúži (inak ho pošle biskupstvo). Biskup je v každej farnosti, kardinál a pápež v prvom kostole. Duchovní stoja cez deň v kostole, klik otvorí okno. Okno je aj v hlavnom menu.
- **Priazeň** sa kupuje darom (500, 2 000, 10 000 €), platí 28 dní. Za ňu biskup pochváli alebo upokojí mesto (kázeň raz za týždeň) a zháňa hlasy v štáte (Governance).
- **Uznanie pápeža** kúpi hlava štátu; jej hlasy potom vážia dvojnásobne.
- **Spoveď**: farár zbiera, čo ľudí ťaží. Vidí to len kult, ktorý vlastní biskupa.
- **Kult na 5. úrovni** biskupa kúpi (20 000 €): kázne a hlasy zadarmo, spovede do archívu kultu, voľba pápeža za 30 000 € (milosrdný, bdelý, mocný).
- Raz za týždeň cirkev rozdá dary rodinám (milosrdný pápež všetko, inak polovicu). Kostol dáva mestu spokojnosť.

## Môj predpoklad (zakladateľ neurčil)
Všetky sumy (v cenovej hladine mesta), dĺžky lehôt, tri povahy pápeža, rúcha (biskup fialová s bielou a zlatom, kardinál šarlát, pápež biela a zlato) a to, že „prepracovanie kultu“ v tejto časti je ovládnutie cirkvi.

## Čo chýba
- Ďalšie úrovne kultu (6 a 7), vlastné pracoviská duchovných mimo kostola, omše a sviatky, grécka viera.
- Neoverené: hranie rukou, viac hráčov, výkon.

Kód: `religion/.../church/`, `core/Church`, `client/ChurchScreen`. Testy `ChurchTest`, `realms_religion:church` (potrebuje Civilization: `-PvsetkyMody`). Snímky `REVIEW_SCENE=cirkev`.
