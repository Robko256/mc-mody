"""Národy modu World: farby, vzory kameňa a príroda. Jediné miesto, kde sa farby menia.

stena/druha/doplnok/ziar/strecha = kameň, druhý materiál, ozdoba, svetlo, krytina; vzor = ako je kameň murovaný.
zem = (vrch, hlina, skala), strom = (kôra, vnútro, lístie, tvar), rast = farby rastlín.
"""
N = {
 "dwarf": dict(sk="Trpasličí", en="Dwarven", stena="667084", druha="3d4454", doplnok="c9753a", ziar="ffa24a", strecha="b8663a", vzor="kvader", krytina="plech", pas="runy",
               zem=("b9783f", "5c4334", "59637a"), strom=("4a3a3a", "a9744c", "b4522c", "ihlican"), rast=("d98f45", "f2c86a")),
 "elf": dict(sk="Elfský", en="Elven", stena="ece7dc", druha="b4c2da", doplnok="d8b45c", ziar="cdeaff", strecha="46589c", vzor="hladky", krytina="supiny", pas="list",
             zem=("c3d0dc", "8b8794", "dcdce4"), strom=("e4e6ee", "f1e6c8", "f0d684", "vysoky"), rast=("f4f0ff", "8fb0ee")),
 "dusk": dict(sk="Súmračný", en="Dusk", stena="343448", druha="54405c", doplnok="c43644", ziar="54d8ec", strecha="1f2030", vzor="ostry", krytina="supiny", pas="trn",
              zem=("49506e", "2c2a38", "3a3a50"), strom=("23212c", "7c4a5c", "ad2c40", "vrba"), rast=("54d8ec", "e0566a")),
 "hill": dict(sk="Kopcový", en="Hillfolk", stena="efddb6", druha="74482a", doplnok="e08b34", ziar="ffd27a", strecha="dcae52", vzor="omietka", krytina="slama", pas="pletenec",
              zem=("ddb452", "8a5f3a", "b59a78"), strom=("7b5236", "d8a468", "e58c36", "gula"), rast=("fff0c0", "e0603a")),
 "drake": dict(sk="Dračí", en="Drakeborn", stena="3b3338", druha="7c2c2c", doplnok="e4ab3a", ziar="ff6c28", strecha="a4342c", vzor="supina", krytina="supiny", pas="plamen",
               zem=("5b4f50", "3a3032", "2b272d"), strom=("2a2428", "e0662c", "f08030", "ihly"), rast=("ff8a3c", "ffd060")),
 "orc": dict(sk="Orčí", en="Orcish", stena="d9caa4", druha="8b573a", doplnok="b4382a", ziar="ffb050", strecha="96603e", vzor="balvan", krytina="koza", pas="zuby",
             zem=("bd6b3e", "7c4630", "a88a72"), strom=("6c5040", "c89468", "c2492e", "dazdnik"), rast=("e8b868", "a83a2a")),
 "goblin": dict(sk="Goblinský", en="Goblin", stena="95835e", druha="a5542c", doplnok="ecc63e", ziar="ffe060", strecha="7d6f78", vzor="plech", krytina="plech", pas="nity",
                zem=("b88e54", "644a34", "7c7462"), strom=("5e5046", "b49a6c", "dc9c34", "vrba"), rast=("f0dc5c", "c87838")),
 "sea": dict(sk="Perlový", en="Pearl", stena="f3e4dc", druha="f0a292", doplnok="46b4c6", ziar="b8fbff", strecha="3a86ac", vzor="vlna", krytina="musla", pas="vlny",
             zem=("f2cfc0", "d8a898", "e8b8ac"), strom=("f0887c", "ffd8cc", "ff9c98", "koral"), rast=("ff7c8c", "8ce0ec")),
 "giant": dict(sk="Obrí", en="Giant", stena="a4cbe8", druha="64748c", doplnok="eef6ff", ziar="8cecff", strecha="7ea8d0", vzor="lad", krytina="supiny", pas="ladik",
               zem=("eaf4fc", "8fa6bc", "6f8298"), strom=("7c92a8", "d8ecf8", "cfe8fa", "ihlican"), rast=("b8e8ff", "ffffff")),
 "bird": dict(sk="Oblačný", en="Skyborn", stena="f5f3f6", druha="96bfe6", doplnok="efc048", ziar="fff2b0", strecha="e88a8c", vzor="hladky", krytina="perie", pas="pero",
              zem=("fbe8ee", "d4c8dc", "c0c8dc"), strom=("f0ecf2", "ffe8c8", "f6b6c8", "gula"), rast=("fff0a0", "a8d0f8")),
 "fox": dict(sk="Líščí", en="Foxkin", stena="f1e4c8", druha="ab2e2c", doplnok="dfa83c", ziar="ffca78", strecha="38333c", vzor="ram", krytina="tasky", pas="oblak",
             zem=("cf5630", "6e4030", "8c8484"), strom=("4a322a", "c88c5c", "d8392c", "vrstvy"), rast=("ffb04c", "f0ece0")),
 "dune": dict(sk="Dúnový", en="Dunefolk", stena="e6a88e", druha="f5ece0", doplnok="28a4b2", ziar="ffe49c", strecha="1f94a6", vzor="kvader", krytina="mozaika", pas="hviezdy",
              zem=("f0b49c", "dc9078", "c87c68"), strom=("a8785c", "e8c89c", "e6b83c", "palma"), rast=("28a4b2", "ff7a80")),
}
