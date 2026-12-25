"""python3 sounds.py: vlastné zvuky krypty (spev, šepot, zvon, krídla) vypočítané z ničoho, bez cudzích nahrávok; výstup OGG do modu Religion."""
import pathlib, subprocess, wave
import numpy as np
SR = 44100; rng = np.random.default_rng(7)
OUT = pathlib.Path(__file__).parents[3] / 'religion/src/main/resources/assets/realms_religion/sounds'
t = lambda s: np.arange(int(s * SR)) / SR
def band(x, lo, hi, soft=.25):
    """Pásmový filter cez spektrum s mäkkými okrajmi."""
    f = np.fft.rfftfreq(len(x), 1 / SR) + 1e-6; g = 1 / (1 + (lo / f) ** (2 / soft)) / (1 + (f / hi) ** (2 / soft)); return np.fft.irfft(np.fft.rfft(x) * g, len(x))
def hall(x, sec, wet):
    """Dozvuk kamennej siene: šum s klesajúcou silou, vysoké tóny zhasnú skôr."""
    k = t(sec); n = rng.standard_normal(len(k)); ir = band(n, 120, 1800) * np.exp(-3.2 * k / sec * 1.6) + band(n, 1800, 6000) * np.exp(-9 * k / sec); ir /= np.sqrt((ir ** 2).sum())
    m = len(x) + len(k); y = np.fft.irfft(np.fft.rfft(x, m) * np.fft.rfft(ir, m), m); return np.pad(x, (0, len(k))) * (1 - wet) + y * wet
def save(name, x, peak=.8, fade=.02):
    x = x - x.mean(); n = int(fade * SR); x[:n] *= np.linspace(0, 1, n); m = min(len(x) // 3, SR // 2); x[-m:] *= np.linspace(1, 0, m); x = x / np.abs(x).max() * peak
    OUT.mkdir(parents=True, exist_ok=True); w = f'/tmp/{name}.wav'
    with wave.open(w, 'wb') as f: f.setnchannels(1); f.setsampwidth(2); f.setframerate(SR); f.writeframes((x * 32767).astype('<i2').tobytes())
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', w, '-map_metadata', '-1', '-c:a', 'libvorbis', '-q:a', '3', str(OUT / f'{name}.ogg')], check=True)
def voice(freq, sec, vowel, seed):
    """Jeden spevák: harmonické tóny s chvením, zosilnené v pásmach samohlásky."""
    r = np.random.default_rng(seed); k = t(sec); f = freq * (1 + .004 * np.sin(2 * np.pi * (4.6 + r.random()) * k + r.random() * 6) + .003 * np.sin(2 * np.pi * .3 * k + r.random() * 6) + (r.random() - .5) * .008); ph = 2 * np.pi * np.cumsum(f) / SR; y = np.zeros(len(k))
    for h in range(1, int(3600 / freq)):
        a = sum(g * np.exp(-((h * freq - c) / w) ** 2) for c, w, g in vowel) + .04; y += a / h ** .45 * np.sin(h * ph + r.random() * 6)
    return y
A, O, U = [(700, 130, 1), (1150, 150, .5), (2500, 300, .12)], [(450, 110, 1), (800, 130, .45), (2500, 300, .07)], [(320, 90, 1), (750, 120, .25), (2300, 300, .04)]
def chant():
    """Hlboký zbor: štyri pomalé akordy v d mol, každý hlas spievajú dvaja."""
    step, total = 3.4, 15.4; x = np.zeros(int(total * SR))
    for i, (ch, v) in enumerate(zip([(73.4, 110, 146.8, 174.6), (73.4, 116.5, 146.8, 196), (65.4, 98, 130.8, 164.8), (73.4, 110, 146.8, 220)], [U, O, A, O])):
        for j, f in enumerate(ch):
            for s in (0, 1):
                y = voice(f, step + 1.4, v, i * 40 + j * 5 + s); k = t(step + 1.4); e = np.minimum(1, k / 1.1) * np.minimum(1, (step + 1.4 - k) / 1.3); at = int((i * step + s * .05) * SR); y = y / np.abs(y).max() * e * (.9 if j < 2 else .6); n = min(len(y), len(x) - at); x[at:at + n] += y[:n]
    save('chant', hall(x, 3, .5), .75, .4)
def whisper(name, seed, sec):
    """Šepot: šum tvarovaný do slabík s meniacou sa samohláskou, nedá sa rozumieť ani slovu."""
    r = np.random.default_rng(seed); x = np.zeros(int(sec * SR)); at = .1
    while at < sec - .5:
        d = .09 + r.random() * .16; k = t(d); n = r.standard_normal(len(k)); hiss = r.random() < .35; c = 500 + r.random() * 500; c2 = 1400 + r.random() * 1100
        y = band(n, 4200, 8000) * .8 if hiss else band(n, c * .8, c * 1.25) + band(n, c2 * .88, c2 * 1.14) * .9 + band(n, 2600, 3400) * .35
        y *= np.sin(np.pi * k / d) ** (.7 if hiss else 1.2); i = int(at * SR); m = min(len(y), len(x) - i); x[i:i + m] += y[:m] * (.5 + r.random() * .5); at += d * (.75 + r.random() * .5) + (.35 + r.random() * .4 if r.random() < .16 else 0)
    save(name, hall(x, 1.6, .35), .6, .1)
def bell():
    k = t(6.5); x = np.zeros(len(k))
    for r, a, d in ((.5, .8, 6), (1, 1, 4.5), (1.19, .7, 3.4), (1.5, .45, 2.6), (2, .6, 2.2), (2.52, .3, 1.4), (3.01, .25, 1.1), (4.1, .18, .7), (5.4, .12, .45)):
        for s in (0, .0016): x += a * np.exp(-k / d * 2.2) * np.sin(2 * np.pi * 131 * r * (1 + s) * k)
    save('bell', hall(x + band(rng.standard_normal(len(k)), 900, 4000) * np.exp(-k * 60) * .8, 2.5, .3), .85, .001)
def wings():
    """Kŕdeľ: tucet párov krídel, každý mávne inokedy, sila stúpne a odznie."""
    k = t(2.6); x = np.zeros(len(k))
    for i in range(14):
        f = 11 + rng.random() * 9; n = band(rng.standard_normal(len(k)), 350 + rng.random() * 300, 2600 + rng.random() * 1500); at = rng.random() * .9; x += n * np.maximum(0, np.sin(2 * np.pi * f * k + rng.random() * 6)) ** 3 * np.exp(-((k - .7 - at) / .55) ** 2) * (.5 + rng.random())
    save('wings', hall(x, 1.2, .25), .7, .05)
chant(); whisper('whisper1', 3, 5.5); whisper('whisper2', 11, 4.5); whisper('whisper3', 23, 6.5); bell(); wings()
