"""Vlastné zvuky premien šiestich členov Elity, vypočítané (žiadne prevzaté nahrávky). Dĺžka 2,4 s, vrchol sedí s animáciami premena_* a vlnou v client/Metamorph.
Spustenie: python3 tools/art/sound/elita.py (treba numpy a ffmpeg)."""
import json, os, subprocess
import numpy as np

R, N = 44100, int(44100 * 2.4)
T = np.arange(N) / R
RNG = np.random.default_rng(7)
OUT = 'elite/src/main/resources/assets/realms_elite'


def env(*points):
    """Lomená obálka hlasitosti: (čas, hodnota)…"""
    x, y = zip(*points)
    return np.interp(T, x, y, left=0, right=0)


def tone(freq, shape=1.0):
    """Sínus s premenlivou frekvenciou (číslo alebo pole)."""
    phase = 2 * np.pi * np.cumsum(np.broadcast_to(freq, N)) / R
    return np.sin(phase) if shape == 1 else np.tanh(np.sin(phase) * shape)


def noise(low, high, sweep=None):
    """Šum v pásme; sweep = (od, do) stredu pásma v čase, spojené z okien."""
    white = RNG.standard_normal(N)
    if sweep is None:
        f = np.fft.rfft(white)
        hz = np.fft.rfftfreq(N, 1 / R)
        out = np.fft.irfft(f * np.exp(-((np.log2(np.maximum(hz, 1)) - np.log2((low * high) ** .5)) / (np.log2(high / low) / 2)) ** 2), N)
        return out / np.abs(out).max()
    size, hop, out = 2048, 512, np.zeros(N + 2048)
    win, hz = np.hanning(size), np.fft.rfftfreq(size, 1 / R)
    for i in range(0, N - size, hop):
        mid = np.interp(i / R, *zip(*sweep))
        out[i:i + size] += win * np.fft.irfft(np.fft.rfft(white[i:i + size] * win) * np.exp(-((np.log2(np.maximum(hz, 1)) - np.log2(mid)) / .5) ** 2), size)
    return out[:N] / np.abs(out).max()


def bell(at, freq, length, parts=((1, 1), (2.76, .5), (5.4, .25), (8.9, .12))):
    t = np.maximum(T - at, 0)
    return sum(a * np.sin(2 * np.pi * freq * k * t) * np.exp(-t * (3 + k) / length) for k, a in parts) * (T >= at)


def hit(at, low, length):
    """Tlmený úder: klesajúci tón a krátky šum."""
    t = np.maximum(T - at, 0)
    return np.sin(2 * np.pi * (low * t + low * .12 * (1 - np.exp(-t * 18)))) * np.exp(-t / length) * (T >= at)


def grains(n, start, end, freq, length):
    out = np.zeros(N)
    for _ in range(n):
        out += bell(RNG.uniform(start, end), freq * 2 ** RNG.uniform(-.8, 1), length, ((1, 1), (2.3, .4))) * RNG.uniform(.3, 1)
    return out / max(1e-6, np.abs(out).max())


def room(x, wet=.3, length=.7):
    """Jednoduchá ozvena miestnosti."""
    n = int(R * length)
    tail = RNG.standard_normal(n) * np.exp(-np.arange(n) / R * 6 / length)
    size = N + n
    y = np.fft.irfft(np.fft.rfft(x, size) * np.fft.rfft(tail, size), size)[:N]
    return x + y / max(1e-6, np.abs(y).max()) * np.abs(x).max() * wet


SOUNDS = {
    # Nekromant: šepot prachu zo zeme, hlboký nádych a vzdialený zvon.
    'necro': lambda: room(noise(0, 0, [(0, 180), (1.3, 900), (2.4, 200)]) * env((0, 0), (.4, .5), (1.3, .9), (2.3, 0)) + tone(np.interp(T, [0, 1.4, 2.4], [46, 62, 41]), 3) * env((0, 0), (.6, .4), (1.5, .55), (2.4, 0)) + bell(1.35, 98, 2.2) * .6, .5, 1),
    # Dimenzionista: priestor sa zatiahne, dva rezy a prasknutie späť.
    'dimen': lambda: room(tone(np.interp(T, [0, 1.45, 1.5, 2.4], [70, 420, 90, 55])) * env((0, 0), (.5, .3), (1.42, .7), (1.5, .8), (2.3, 0)) + tone(np.interp(T, [0, 1.45, 1.5, 2.4], [73, 431, 92, 54])) * env((0, 0), (.5, .3), (1.42, .6), (1.5, .2), (2.3, 0))
                             + noise(0, 0, [(0, 6000), (1.45, 700), (2.4, 300)]) * env((0, 0), (.45, .1), (.55, .5), (.75, .1), (.95, .5), (1.15, .1), (1.45, .7), (1.6, .1), (2.2, 0)) + hit(1.47, 48, .28), .35),
    # Prízrak: sklo sa rozsype a poskladá, pod ním dych.
    'prizrak': lambda: room(grains(46, .35, 1.5, 2100, .28) * env((0, .7), (.6, 1), (1.5, .8), (2.4, .2)) + noise(0, 0, [(0, 900), (.8, 2600), (1.6, 700), (2.4, 500)]) * env((0, 0), (.5, .35), (1.4, .3), (2.3, 0)) + bell(1.45, 1318, .8) * .45, .5),
    # Architekt mysle: spievajúca miska, súzvuk, ktorý sa pomaly rozladí a zladí.
    'architekt': lambda: room(sum(tone(f * (1 + d * np.interp(T, [0, .7, 1.5, 2.4], [0, 1, 0, 0]))) for f, d in ((220, .02), (277, -.03), (330, .03), (440, -.015))) * env((0, 0), (.5, .16), (1.5, .28), (2.4, 0)) + grains(18, .5, 1.5, 700, .5) * .3 + bell(1.5, 440, 1.6) * .35, .45, 1),
    # Sudca: tri údery kladiva a čistý zvon.
    'sudca': lambda: room(sum(hit(t, 78, .12) + noise(900, 3200) * np.exp(-np.maximum(T - t, 0) * 60) * (T >= t) * .5 for t in (.1, .42, .74)) + sum(tone(f) for f in (196, 294, 392)) * env((.7, 0), (1.4, .16), (2.4, 0)) + bell(1.6, 392, 2) * .7, .4, .9),
    # Vládca svorky: chrčanie, praskanie kostí a rev.
    'svorka': lambda: room(tone(np.interp(T, [0, 1.1, 1.25, 1.9, 2.4], [58, 74, 148, 118, 60]) * (1 + .05 * noise(20, 60)), 5) * (1 + .6 * noise(24, 60)) * env((0, 0), (.3, .22), (1.05, .35), (1.22, .95), (1.75, .7), (2.35, 0)) + noise(0, 0, [(0, 300), (1.1, 420), (1.25, 1100), (2, 700), (2.4, 300)]) * env((0, 0), (.4, .2), (1.1, .25), (1.25, 1), (1.8, .6), (2.35, 0))
                              + sum(noise(500, 2400) * np.exp(-np.maximum(T - t, 0) * 90) * (T >= t) * .55 for t in (.5, .62, .78, .85, 1.0)) + hit(1.22, 44, .3) * .8, .35),
}

if __name__ == '__main__':
    os.makedirs(OUT + '/sounds/premena', exist_ok=True)
    for name, make in SOUNDS.items():
        x = make()
        x = np.tanh(x / np.abs(x).max() * 1.4)
        x *= np.minimum(1, np.minimum(T / .01, (T[-1] - T) / .15)) * .85 / np.abs(x).max()
        subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 's16le', '-ar', str(R), '-ac', '1', '-i', '-', '-c:a', 'libvorbis', '-q:a', '4', f'{OUT}/sounds/premena/{name}.ogg'], input=(x * 32767).astype('<i2').tobytes(), check=True)
    with open(OUT + '/sounds.json', 'w') as f:
        json.dump({f'premena.{n}': {'subtitle': f'realms_elite.sound.premena.{n}', 'sounds': [f'realms_elite:premena/{n}']} for n in SOUNDS}, f, indent=2)
        f.write('\n')
    print('zvuky:', ', '.join(SOUNDS))
