---
name: realms-kniznice
description: Výber, overenie a pridanie externej knižnice alebo modu do REALMS. Použi skôr, než začneš písať vlastný technický systém (animácie, UI, efekty, premeny, AI, svet) alebo pridávať závislosť.
---

# REALMS – externé knižnice

1. Najprv `docs/dev/kniznice.md`: čo je schválené, kandidát alebo zamietnuté a prečo. Zamietnuté neskúšaj znova, kým sa nezmenila verzia alebo licencia.
2. Overenie novej knižnice cez Modrinth API: `https://api.modrinth.com/v2/project/<slug>/version?loaders=["neoforge"]&game_versions=["26.1.2"]`. Bez verzie pre 26.1.2 a NeoForge = zamietnuté. Všeobecný User-Agent, žiadne meno ani e-mail.
3. Licencia musí ísť s GPL-3.0: MIT, Apache-2.0, BSD, LGPL-3, MPL-2, GPL-3. Nejde CC BY-NC, Polyform ani „všetky práva vyhradené“ (tie nanajvýš ako voliteľný mod hráča, nikdy pribalené).
4. Vezmi ju, len ak odstráni našu prácu a zvládne ju lepšie. Dva nástroje na to isté nechceme.
5. Pridanie: ID verzie do koreňového `gradle.properties`, `jarJar(implementation("maven.modrinth:<slug>:${...}"))` do modulu, závislosť s rozsahom do `neoforge.mods.toml`, riadok do `NOTICE.md` a do katalógu.
6. Knižnicu smie poznať jediná naša trieda (adaptér, vzor `economy/client/motion/Motions`). Moduly volajú adaptér.
7. API čítaj z JAR knižnice (`javap`), nie z pamäti. Hotové je to až po builde, GameTestoch servera a snímke z hry.
