"""Kľúčové snímky pohybu musia ísť podľa času. JavaScript totiž zapíše celé sekundy („1“) pred zlomky („0.5“) a GeckoLib potom pohyb trhá."""


def usporiadaj(pohyby):
    for pohyb in pohyby.values():
        for kost in pohyb.get('bones', {}).values():
            for kanal, snimky in kost.items():
                if isinstance(snimky, dict) and all(k.replace('.', '', 1).isdigit() for k in snimky):
                    kost[kanal] = dict(sorted(snimky.items(), key=lambda s: float(s[0])))
    return pohyby
