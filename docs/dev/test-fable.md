# Tvrdý audit Economy (Fable) – priebežný denník

Vetva `test/fable-audit` (z main `93c9452`). Cieľ: mod rozbiť. Ku každej chybe najprv zlyhávajúci test, potom oprava. Balans a schválené rozhodnutia sa nemenia, návrhy sú zvlášť na konci.

## Krok 1 – východiskový stav (22. 12. 2026)
- `./gradlew build`: OK, JUnit 169/169.
- `./gradlew :economy:runGameTestServer`: 52/52.
- Rozsah: 310 súborov Java, asi 51 700 riadkov (jadro bez klienta asi 23 500).
