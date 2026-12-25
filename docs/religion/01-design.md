# REALMS – Religion: design

25. 12. 2026. Brainstorming; only explicitly approved decisions are canon. No implementation authorized by this document yet.

## 1. Nature of religion — APPROVED (C)
Realms uses a hybrid system: real supernatural entities exist, but NPCs and players can also worship nonexistent gods, nature, ancestors, players or Elite members. Worship alone does not grant supernatural power. Religious affiliation and institutional authority are distinct from magical power. This allows different beliefs, nonbelief, public churches and secret cults to coexist. Exact supernatural intervention, effects of worship and the relationship to Supreme remain open. The scope of playable religions is narrowed by the later decision below.

## Integration constraints
Religion owns faith, doctrines, affiliation, churches/cults, clergy and rites. Civilization owns people and buildings; integrate via existing C9 church rules, CitizenEvent/SettlementEvent and FAITH mood channel. Economy owns all money and property; Governance owns legal status and political authority; Magic/Elite owns supernatural effects. Reuse shared time, hub, guide and the common UI. No duplicate population, financial ledger or magic system. Further details require design approval and technical audit.

## 2. Scope correction — APPROVED by founder (25. 12. 2026)
- Prefer at most five well-developed churches/religious traditions over numerous shallow ones. No open-ended procedural generation of additional fictional pantheons or religions in the initial scope. The only mythology/pantheon selected is the Greek pantheon. Christianity (Catholic Church is an acceptable concrete direction) and worship of Elite are also included. Exact additional slots are not requested or approved.
- Elite worship is required as a concept; how followers worship, whether individual members or a collective, public vs secret identities, and possible rites remain open for design. Worship does not automatically grant Elite power or reveal Supreme.
- Configurable hierarchy is accepted. Religious infrastructure must be reduced to the minimum to avoid unnecessary world overhead; reuse Civilization's existing church/crypt and common physical building system rather than requiring many additional building types. Exact building variants remain a proposal.
- Earlier expansive proposals for arbitrary religions, many bespoke buildings and broad fictional pantheons are superseded by this correction. Other design details in 02-proposal.md remain proposals, not blanket approvals.

## 3. Religion core — approved 25. 12. 2026
The founder accepted the immediately preceding three-tradition proposal with an additional requirement: **every Elite member embodies a god of a particular domain.** The domain reflects the member's original Elite portfolio; this is a distinct pantheon of Elite, not the Greek Olympians. Final specific divine titles and future positions are settled with the Elite design; do not unlock powers through worship.

- Initial three traditions, at most five total in the intended scope. Two slots remain intentionally empty.
- Greek religion: twelve Olympians and significant secondary deities, choice of patron deity, dedications to a deity or the full pantheon, offerings, blessings, festivities, oracles, relatively decentralized clergy. Real supernatural intervention, if present, belongs to Magic.
- Catholic Church: pope, cardinals, archbishops, bishops, priests, religious orders, dioceses/archdioceses, conclave/papal election, rites, church property and international diplomacy, potential church state via Governance. Player can attain church leadership. Represent Christianity as a religious institution, not a claim about real-world theology or proof of its metaphysical truth.
- Elite: one shared church, with founder as highest venerated authority, other Elite members subordinate to founder within Elite canon. Every member embodies their own domain god; faithful may worship the whole pantheon or a particular member. Sacred titles and symbols can conceal civil identities. High priest and subordinate clergy administer the institution. Individual Elite members can communicate and grant actual supernatural blessings via Elite/Magic abilities, not through an independent Religion spell system. Worship never adds or removes Elite power, never automatically makes someone a member. Supreme is excluded from public religion and remains secret.
- Infrastructure: only three universal categories for the initial design: local temple/church, cathedral/great temple (higher administration), ecclesiastical headquarters. Common building system, shared base functionality with configurable visual/dedication variants; existing Civilization church/crypt is the starting foundation. No distinct buildings for every deity; altar and symbols determine dedication. No extra world structure spam.
- The previous expansive 02-proposal is historical; only compatible implementation ideas can be used as proposals. Final exact numerical balancing, titles, costs, physical visual variants, details of Greek pantheon, Elite worship interaction and supernatural effects remain open. No implementation or tests claimed here.

## 4. Current implementation brief (delegated design)
The founder expressly requested that ChatGPT research other mods and real-world religious institutions and develop the most functional implementation design. See [03-implementation-brief.md](03-implementation-brief.md) for the current three-milestone plan, research, tunable defaults, quality requirements and acceptance tests. It supersedes 02-proposal.md as the working implementation reference; the approved scope above remains authoritative. No code implemented or tests run in this design session.

## 5. Kult Siedmich — rozhodnutia zakladateľa 25. 12. 2026
Elite má trvalo tajný kult so siedmimi úrovňami, ktorý jej pripravuje ľudí (nie verejnú cirkev); grécki bohovia mlčia, bohmi sú všetci siedmi. Podrobnosti a nové poradie: [04-kult-siedmich.md](04-kult-siedmich.md). Kde sa líši od častí 3 a 4, platí časť 1 toho dokumentu.
