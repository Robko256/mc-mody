"""Vlastné zvuky kasína (docs/economy/59), vypočítané, žiadne prevzaté nahrávky. Časy sedia s pohybom: valce `CasinoEntity.STOPS`, guľôčka `CasinoEntity.BALL`.
Spustenie: python3 tools/art/sound/kasino.py (treba numpy a ffmpeg)."""
import json, os, subprocess
import numpy as np

R, OUT = 44100, 'economy/src/main/resources/assets/realms_economy'
RNG = np.random.default_rng(21)


class S:
    """Zvuk dĺžky `n` sekúnd, do ktorého sa pridávajú vrstvy."""
    def __init__(s, n): s.t = np.arange(int(R * n)) / R; s.x = np.zeros(len(s.t))

    def bell(s, at, f, long, vol=1, parts=((1, 1), (2.76, .45), (5.4, .2))):
        t = np.maximum(s.t - at, 0); s.x += vol * sum(a * np.sin(2 * np.pi * f * k * t) * np.exp(-t * (3 + k) / long) for k, a in parts) * (s.t >= at); return s

    def click(s, at, f=2200, long=.012, vol=1):
        """Krátke drevené alebo kovové ťuknutie: šum v pásme okolo f."""
        t = np.maximum(s.t - at, 0); n = s.band(f, .7); s.x += vol * n * np.exp(-t / long) * (s.t >= at); return s

    def band(s, f, width):
        q = np.fft.rfft(RNG.standard_normal(len(s.t))); hz = np.fft.rfftfreq(len(s.t), 1 / R)
        o = np.fft.irfft(q * np.exp(-((np.log2(np.maximum(hz, 1)) - np.log2(f)) / width) ** 2), len(s.t)); return o / np.abs(o).max()

    def thud(s, at, f, long, vol=1):
        t = np.maximum(s.t - at, 0); s.x += vol * np.sin(2 * np.pi * (f * t + f * .1 * (1 - np.exp(-t * 20)))) * np.exp(-t / long) * (s.t >= at); return s

    def env(s, *p): return np.interp(s.t, *zip(*p), left=0, right=0)


def paka():
    """Páka cvakne, valce sa rozbehnú a jeden po druhom zastanú."""
    s = S(2.6)
    s.thud(.01, 120, .05, .9).click(.01, 900, .03, .8)
    stops, at = (.9, 1.5, 2.2), .1                                 # 18, 30 a 44 tikov
    while at < stops[2]:
        s.click(at, 2600, .006, .16 + .1 * sum(at < q for q in stops)); at += .045 + .012 * sum(at >= q for q in stops)
    for q in stops: s.thud(q, 170, .05, .9).click(q, 1300, .02, .9).bell(q, 1046, .25, .25)
    return s.x, s.t


def gulka():
    """Guľôčka obieha po dreve, spomaľuje, preskakuje priehradky a zapadne."""
    s = S(5.2); s.x += s.band(950, .9) * s.env((0, 0), (.25, .5), (2.4, .4), (3.7, .12), (4, 0)) * (1 + .5 * np.sin(2 * np.pi * np.cumsum(np.interp(s.t, (0, 4), (3.4, 1.1))) / R))
    at, gap = 3.4, .07
    while at < 4.75: s.click(at, 3000, .009, .8 * (1 - (at - 3.4) / 2.2)).bell(at, 2400, .06, .2); at += gap; gap *= 1.16
    s.thud(5 - .05, 240, .04, .7).click(5 - .05, 2000, .015, .9)
    return s.x, s.t


def vyhra():
    """Stúpajúci súzvuk a spŕška mincí."""
    s = S(2.2)
    for i, f in enumerate((523, 659, 784, 1046, 1318)): s.bell(.02 + i * .085, f, .9, .55)
    for i in range(26): s.bell(.35 + RNG.uniform(0, 1.1) ** 1.2, RNG.uniform(2300, 4200), .16, RNG.uniform(.1, .28), ((1, 1), (1.53, .6), (2.4, .3)))
    return s.x, s.t


def jackpot():
    """Hlavná výhra: dva razy stúpajúca fanfára a dlhý dážď mincí."""
    s = S(4)
    for r in (0, .62):
        for i, f in enumerate((523, 659, 784, 1046)): s.bell(.02 + r + i * .12, f, 1.2, .6).bell(.02 + r + i * .12, f * 1.5, 1, .25)
    for f in (523, 784, 1046, 1568): s.bell(1.35, f, 2.6, .4)
    for i in range(80): s.bell(.6 + RNG.uniform(0, 2.6), RNG.uniform(2200, 4400), .16, RNG.uniform(.08, .24), ((1, 1), (1.53, .6), (2.4, .3)))
    return s.x, s.t


def zetony():
    s = S(.6)
    for at, v in ((.03, .8), (.09, .6), (.13, .7), (.22, .4), (.3, .25)): s.click(at, 3400, .012, v).bell(at, 1900 + v * 500, .07, v * .4)
    return s.x, s.t


SOUNDS = {'paka': paka, 'gulka': gulka, 'vyhra': vyhra, 'jackpot': jackpot, 'zetony': zetony}

if __name__ == '__main__':
    os.makedirs(OUT + '/sounds/kasino', exist_ok=True)
    for name, make in SOUNDS.items():
        x, t = make()
        n = int(R * .25); tail = RNG.standard_normal(n) * np.exp(-np.arange(n) / R * 22); size = len(x) + n   # krátka ozvena sály
        y = np.fft.irfft(np.fft.rfft(x, size) * np.fft.rfft(tail, size), size)[:len(x)]
        x = x + y / np.abs(y).max() * np.abs(x).max() * .16
        x = np.tanh(x / np.abs(x).max() * 1.3); x *= np.minimum(1, np.minimum(t / .004, (t[-1] - t) / .1)); x *= .8 / np.abs(x).max()
        subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 's16le', '-ar', str(R), '-ac', '1', '-i', '-', '-map_metadata', '-1', '-fflags', '+bitexact', '-c:a', 'libvorbis', '-q:a', '4', f'{OUT}/sounds/kasino/{name}.ogg'], input=(x * 32767).astype('<i2').tobytes(), check=True)
    with open(OUT + '/sounds.json', 'w') as f:
        json.dump({f'casino.{n}': {'subtitle': f'realms_economy.sound.casino.{n}', 'sounds': [f'realms_economy:kasino/{n}']} for n in SOUNDS}, f, indent=2)
        f.write('\n')
    print('zvuky:', ', '.join(SOUNDS))
